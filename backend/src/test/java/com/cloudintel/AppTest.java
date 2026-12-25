package com.cloudintel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anthropic.core.ObjectMappers;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.AssumeRoleRequest;
import software.amazon.awssdk.services.sts.model.AssumeRoleResponse;
import software.amazon.awssdk.services.sts.model.StsException;

/** Runs the whole backend against a real PostgreSQL, with stand-ins for AWS and Claude. */
@SpringBootTest(
        properties = {
            "app.aws.principal-arn=arn:aws:iam::999999999999:role/server",
            "app.ai.api-key=test-key",
            "app.ai.daily-request-limit=2"
        })
@AutoConfigureMockMvc
@Testcontainers
class AppTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    static final List<String> claudeRequests = new CopyOnWriteArrayList<>();
    static final HttpServer claude = startClaude();

    @DynamicPropertySource
    static void claudeUrl(DynamicPropertyRegistry registry) {
        registry.add("app.ai.base-url", () -> "http://localhost:" + claude.getAddress().getPort());
    }

    @AfterAll
    static void stopClaude() {
        claude.stop(0);
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    StsClient sts;

    @Test
    void demoAccountFlowsThroughToDashboardInsightsAndAi() throws Exception {
        var session = register();
        String id = addDemo(session, "AWS");
        waitForStatus(session, id, "ACTIVE");

        mvc.perform(get("/api/dashboard").param("days", "90").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dates.length()").value(90))
                .andExpect(jsonPath("$.series[0].values.length()").value(90))
                .andExpect(jsonPath("$.previousTotal").isNumber());
        mvc.perform(get("/api/dashboard").param("provider", "GCP").session(session))
                .andExpect(jsonPath("$.total").value(0.0));
        mvc.perform(get("/api/insights").session(session))
                .andExpect(jsonPath("$.recommendations.length()").value(7))
                .andExpect(jsonPath("$.anomalies[0].service").value("AWS Lambda"));

        // The second read comes from the stored summary.
        for (int i = 0; i < 2; i++) {
            mvc.perform(get("/api/ai/summary").session(session))
                    .andExpect(jsonPath("$.writtenByAi").value(true))
                    .andExpect(jsonPath("$.headline").value("Costs rose."));
        }
        assertThat(claudeRequests).hasSize(1);
        assertThat(claudeRequests.getFirst())
                .contains("claude-opus-5-6", "\"fallbacks\":\"default\"", "json_schema", "\"effort\":\"medium\"");

        ask(session).andExpect(status().isOk()).andExpect(jsonPath("$.answer").value("Servers."));
        ask(session).andExpect(status().isTooManyRequests());
    }

    @Test
    void workspacesCannotSeeEachOther() throws Exception {
        var owner = register();
        String id = addDemo(owner, "GCP");
        waitForStatus(owner, id, "ACTIVE");
        var stranger = register();

        mvc.perform(get("/api/connections").session(stranger))
                .andExpect(jsonPath("$.connections.length()").value(0));
        mvc.perform(get("/api/dashboard").param("connectionId", id).session(stranger))
                .andExpect(jsonPath("$.total").value(0.0));
        mvc.perform(delete("/api/connections/" + id).session(stranger).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(json(post("/api/connections/" + id + "/sync"), "{}").session(stranger))
                .andExpect(status().isNotFound());
    }

    @Test
    void requestsNeedASessionAndACsrfToken() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/connections/demo")
                        .session(register())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"AWS\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void repeatedWrongPasswordsLockTheAccount() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        register(email);
        for (int i = 0; i < 10; i++) {
            login(email, "wrong password").andExpect(status().isUnauthorized());
        }
        login(email, "correct horse").andExpect(status().isTooManyRequests());
    }

    @Test
    void awsRoleMustRequireTheExternalId() throws Exception {
        var session = register();
        String id = read(
                mvc.perform(json(post("/api/connections/aws"), "{\"name\":\"Production\"}").session(session))
                        .andExpect(status().isCreated()),
                "$.id");
        String template = mvc.perform(get("/api/connections/" + id + "/template").session(session))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("arn:aws:iam::999999999999:role/server")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String externalId = template.replaceAll("(?s).*sts:ExternalId: \"([^\"]+)\".*", "$1");

        // A role that lets in any external ID is refused.
        when(sts.assumeRole(any(Consumer.class))).thenReturn(credentials());
        role(session, id).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("external ID")));

        // A role that only accepts ours passes the check and starts an import.
        when(sts.assumeRole(any(Consumer.class))).thenAnswer(call -> {
            var request = AssumeRoleRequest.builder();
            call.<Consumer<AssumeRoleRequest.Builder>>getArgument(0).accept(request);
            if (!externalId.equals(request.build().externalId())) {
                throw StsException.builder().message("denied").build();
            }
            return credentials();
        });
        role(session, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SYNCING"));
    }

    private org.springframework.test.web.servlet.ResultActions role(MockHttpSession session, String id)
            throws Exception {
        return mvc.perform(json(
                        post("/api/connections/" + id + "/role"),
                        "{\"roleArn\":\"arn:aws:iam::123456789012:role/CostReader\"}")
                .session(session));
    }

    private org.springframework.test.web.servlet.ResultActions ask(MockHttpSession session) throws Exception {
        return mvc.perform(json(post("/api/ai/ask"), "{\"question\":\"What costs most?\"}").session(session));
    }

    private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
        return mvc.perform(json(
                post("/api/auth/login"), "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    private MockHttpSession register() throws Exception {
        return register(UUID.randomUUID() + "@example.com");
    }

    private MockHttpSession register(String email) throws Exception {
        return (MockHttpSession) mvc.perform(json(
                        post("/api/auth/register"),
                        "{\"email\":\"%s\",\"password\":\"correct horse\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn()
                .getRequest()
                .getSession();
    }

    private String addDemo(MockHttpSession session, String provider) throws Exception {
        return read(
                mvc.perform(json(post("/api/connections/demo"), "{\"provider\":\"" + provider + "\"}")
                                .session(session))
                        .andExpect(status().isCreated()),
                "$.id");
    }

    private void waitForStatus(MockHttpSession session, String id, String expected) throws Exception {
        String status = null;
        for (int i = 0; i < 100 && !expected.equals(status); i++) {
            Thread.sleep(100);
            status = read(mvc.perform(get("/api/connections").session(session)), "$.connections[0].status");
        }
        assertThat(status).isEqualTo(expected);
    }

    private static String read(org.springframework.test.web.servlet.ResultActions result, String path)
            throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static AssumeRoleResponse credentials() {
        return AssumeRoleResponse.builder()
                .credentials(c -> c.accessKeyId("a").secretAccessKey("b").sessionToken("c"))
                .build();
    }

    private static HttpServer startClaude() {
        try {
            var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/v1/messages", exchange -> {
                String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                claudeRequests.add(request);
                String text = request.contains("<question>")
                        ? "{\"answer\":\"Servers.\"}"
                        : "{\"headline\":\"Costs rose.\",\"points\":[\"Check Lambda.\"]}";
                byte[] body = """
                        {"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-6",
                         "content":[{"type":"text","text":%s}],"stop_reason":"end_turn","stop_sequence":null,
                         "usage":{"input_tokens":1,"output_tokens":1}}"""
                        .formatted(ObjectMappers.jsonMapper().writeValueAsString(text))
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

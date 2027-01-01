package com.cloudintel.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = {
    "app.aws.principal-arn=arn:aws:iam::999999999999:role/test",
    "app.ai.api-key=test-key"
})
@AutoConfigureMockMvc
@Testcontainers
class AuthTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;

    // ── Registration ──

    @Test
    void registerSucceeds() throws Exception {
        String email = uniqueEmail();
        mvc.perform(json(post("/api/auth/register"),
                        body(email, "longpassword1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void registerReturnsSanitizedResponse() throws Exception {
        String email = uniqueEmail();
        String response = mvc.perform(json(post("/api/auth/register"),
                        body(email, "longpassword1")))
                .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain("password", "hash", "workspace_id");
    }

    @Test
    void registerDuplicateEmail() throws Exception {
        String email = uniqueEmail();
        mvc.perform(json(post("/api/auth/register"), body(email, "longpassword1")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/register"), body(email, "longpassword2")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("An account with this email already exists."));
    }

    @Test
    void registerDuplicateEmailCaseInsensitive() throws Exception {
        String base = uniqueEmail();
        mvc.perform(json(post("/api/auth/register"), body(base, "longpassword1")))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/auth/register"), body(base.toUpperCase(), "longpassword2")))
                .andExpect(status().isConflict());
    }

    @Test
    void registerInvalidEmail() throws Exception {
        mvc.perform(json(post("/api/auth/register"), body("not-an-email", "longpassword1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Enter a valid email address."));
    }

    @Test
    void registerEmptyEmail() throws Exception {
        mvc.perform(json(post("/api/auth/register"),
                        "{\"email\":\"\",\"password\":\"longpassword1\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerEmptyPassword() throws Exception {
        mvc.perform(json(post("/api/auth/register"),
                        "{\"email\":\"%s\",\"password\":null}".formatted(uniqueEmail())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerPasswordTooShort() throws Exception {
        mvc.perform(json(post("/api/auth/register"), body(uniqueEmail(), "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Use a password of at least 10 characters."));
    }

    @Test
    void registerPasswordExactlyTenChars() throws Exception {
        mvc.perform(json(post("/api/auth/register"), body(uniqueEmail(), "exactly10!")))
                .andExpect(status().isOk());
    }

    @Test
    void registerPasswordTooLong() throws Exception {
        String longPassword = "a".repeat(73);
        mvc.perform(json(post("/api/auth/register"), body(uniqueEmail(), longPassword)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The password is too long."));
    }

    @Test
    void registerHashesPassword() throws Exception {
        String email = uniqueEmail();
        String password = "mySecretPass123";
        mvc.perform(json(post("/api/auth/register"), body(email, password)))
                .andExpect(status().isOk());

        String storedHash = jdbc.sql("select password_hash from app_user where email = :email")
                .param("email", email)
                .query(String.class)
                .single();
        assertThat(storedHash).startsWith("{bcrypt}$2");
        assertThat(storedHash).doesNotContain(password);
    }

    @Test
    void registerCreatesWorkspaceAndUser() throws Exception {
        String email = uniqueEmail();
        mvc.perform(json(post("/api/auth/register"), body(email, "longpassword1")))
                .andExpect(status().isOk());

        Long userCount = jdbc.sql("select count(*) from app_user where email = :email")
                .param("email", email)
                .query(Long.class)
                .single();
        assertThat(userCount).isEqualTo(1);
    }

    @Test
    void registerCreatesSession() throws Exception {
        var result = mvc.perform(json(post("/api/auth/register"),
                        body(uniqueEmail(), "longpassword1")))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNotNull();
    }

    // ── Login ──

    @Test
    void loginSucceeds() throws Exception {
        String email = uniqueEmail();
        register(email, "longpassword1");
        mvc.perform(json(post("/api/auth/login"), body(email, "longpassword1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void loginWrongPassword() throws Exception {
        String email = uniqueEmail();
        register(email, "longpassword1");
        mvc.perform(json(post("/api/auth/login"), body(email, "wrongpassword")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The email or password is wrong."));
    }

    @Test
    void loginUnregisteredEmail() throws Exception {
        mvc.perform(json(post("/api/auth/login"), body("nobody@example.com", "somepassword1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The email or password is wrong."));
    }

    @Test
    void loginEmptyCredentials() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginCaseInsensitiveEmail() throws Exception {
        String email = uniqueEmail();
        register(email, "longpassword1");
        mvc.perform(json(post("/api/auth/login"), body(email.toUpperCase(), "longpassword1")))
                .andExpect(status().isOk());
    }

    @Test
    void loginResetsFailedCountOnSuccess() throws Exception {
        String email = uniqueEmail();
        register(email, "longpassword1");
        for (int i = 0; i < 5; i++) {
            mvc.perform(json(post("/api/auth/login"), body(email, "wrong")))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(json(post("/api/auth/login"), body(email, "longpassword1")))
                .andExpect(status().isOk());

        int failedLogins = jdbc.sql("select failed_logins from app_user where email = :email")
                .param("email", email)
                .query(Integer.class)
                .single();
        assertThat(failedLogins).isZero();
    }

    // ── Session & protected endpoints ──

    @Test
    void protectedEndpointRequiresAuth() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/connections")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void meReturnsCurrentUser() throws Exception {
        String email = uniqueEmail();
        MockHttpSession session = registerSession(email, "longpassword1");
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        MockHttpSession session = registerSession(uniqueEmail(), "longpassword1");
        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void csrfEndpointAccessible() throws Exception {
        mvc.perform(get("/api/auth/csrf")).andExpect(status().isNoContent());
    }

    @Test
    void mutationWithoutCsrfTokenFails() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(uniqueEmail(), "longpassword1")))
                .andExpect(status().isForbidden());
    }

    // ── Helpers ──

    private void register(String email, String password) throws Exception {
        mvc.perform(json(post("/api/auth/register"), body(email, password)))
                .andExpect(status().isOk());
    }

    private MockHttpSession registerSession(String email, String password) throws Exception {
        return (MockHttpSession) mvc.perform(json(post("/api/auth/register"), body(email, password)))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession();
    }

    private static String uniqueEmail() {
        return UUID.randomUUID() + "@test.example.com";
    }

    private static String body(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String body) {
        return req.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}

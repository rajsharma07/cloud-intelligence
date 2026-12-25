package com.cloudintel.connection;

import com.cloudintel.auth.CurrentUser;
import com.cloudintel.config.AppProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/connections")
class ConnectionController {

    private final ConnectionService service;
    private final AppProperties properties;

    ConnectionController(ConnectionService service, AppProperties properties) {
        this.service = service;
        this.properties = properties;
    }

    record ConnectionView(
            UUID id,
            Provider provider,
            String name,
            boolean demo,
            Connection.Status status,
            String roleArn,
            Instant lastSyncedAt,
            String lastError) {

        static ConnectionView of(Connection c) {
            return new ConnectionView(
                    c.id(), c.provider(), c.name(), c.demo(), c.status(), c.roleArn(), c.lastSyncedAt(), c.lastError());
        }
    }

    record ConnectionList(boolean awsConfigured, List<ConnectionView> connections) {}

    record DemoRequest(@NotNull(message = "Choose a provider.") Provider provider) {}

    record AwsRequest(
            @NotBlank(message = "Give the account a name.") @Size(max = 80, message = "Use a shorter name.")
                    String name) {}

    record RoleRequest(
            @NotNull(message = "Enter the role ARN.")
                    @Pattern(
                            regexp = "arn:aws[a-z-]*:iam::\\d{12}:role/[\\w+=,.@/-]{1,512}",
                            message = "Enter a role ARN such as arn:aws:iam::123456789012:role/CostReader.")
                    String roleArn) {}

    @GetMapping
    ConnectionList list(@AuthenticationPrincipal CurrentUser user) {
        return new ConnectionList(
                properties.aws().configured(),
                service.list(user.workspaceId()).stream().map(ConnectionView::of).toList());
    }

    @PostMapping("/demo")
    @ResponseStatus(HttpStatus.CREATED)
    ConnectionView addDemo(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody DemoRequest body) {
        return ConnectionView.of(service.addDemo(user.workspaceId(), body.provider()));
    }

    @PostMapping("/aws")
    @ResponseStatus(HttpStatus.CREATED)
    ConnectionView beginAws(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody AwsRequest body) {
        return ConnectionView.of(service.beginAws(user.workspaceId(), body.name()));
    }

    @GetMapping("/{id}/template")
    ResponseEntity<String> template(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID id) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_YAML)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename("cloud-intelligence-role.yaml")
                                .build()
                                .toString())
                .body(service.awsTemplate(user.workspaceId(), id));
    }

    @PostMapping("/{id}/role")
    ConnectionView verify(
            @AuthenticationPrincipal CurrentUser user, @PathVariable UUID id, @Valid @RequestBody RoleRequest body) {
        return ConnectionView.of(service.verifyAws(user.workspaceId(), id, body.roleArn()));
    }

    @PostMapping("/{id}/sync")
    ConnectionView sync(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID id) {
        return ConnectionView.of(service.syncNow(user.workspaceId(), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal CurrentUser user, @PathVariable UUID id) {
        service.delete(user.workspaceId(), id);
    }
}

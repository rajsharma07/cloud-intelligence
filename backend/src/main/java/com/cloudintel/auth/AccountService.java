package com.cloudintel.auth;

import com.cloudintel.config.ApiException;
import com.cloudintel.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private static final int MAX_FAILED_LOGINS = 10;
    private static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final AppProperties properties;
    private final Clock clock;
    private final String unknownUserHash;

    AccountService(JdbcClient jdbc, PasswordEncoder passwords, AppProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.properties = properties;
        this.clock = clock;
        this.unknownUserHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public CurrentUser register(String rawEmail, String password) {
        if (!properties.registrationEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "New sign-ups are turned off on this server.");
        }
        // bcrypt only reads the first 72 bytes.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The password is too long.");
        }
        String email = normalize(rawEmail);
        UUID workspaceId = jdbc.sql("insert into workspace (name) values (:name) returning id")
                .param("name", email)
                .query(UUID.class)
                .single();
        try {
            UUID id = jdbc.sql("""
                            insert into app_user (workspace_id, email, password_hash)
                            values (:workspace, :email, :hash) returning id""")
                    .param("workspace", workspaceId)
                    .param("email", email)
                    .param("hash", passwords.encode(password))
                    .query(UUID.class)
                    .single();
            return new CurrentUser(id, workspaceId, email);
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
    }

    public CurrentUser login(String rawEmail, String password) {
        String email = normalize(rawEmail);
        var user = jdbc.sql("select id, workspace_id, password_hash, locked_until from app_user where email = :email")
                .param("email", email)
                .query((rs, n) -> new StoredUser(
                        rs.getObject("id", UUID.class),
                        rs.getObject("workspace_id", UUID.class),
                        rs.getString("password_hash"),
                        rs.getTimestamp("locked_until")))
                .optional()
                .orElse(null);
        if (user == null) {
            // Same work as a real check, so response time doesn't reveal which emails exist.
            passwords.matches(password, unknownUserHash);
            throw badCredentials();
        }
        Instant now = clock.instant();
        if (user.lockedUntil() != null && user.lockedUntil().toInstant().isAfter(now)) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS, "Too many failed sign-ins. Try again in 15 minutes.");
        }
        if (!passwords.matches(password, user.passwordHash())) {
            jdbc.sql("""
                            update app_user set
                                locked_until = case when failed_logins + 1 >= :max then cast(:until as timestamptz) end,
                                failed_logins = case when failed_logins + 1 >= :max then 0 else failed_logins + 1 end
                            where id = :id""")
                    .param("max", MAX_FAILED_LOGINS)
                    .param("until", Timestamp.from(now.plus(LOCK_TIME)))
                    .param("id", user.id())
                    .update();
            throw badCredentials();
        }
        jdbc.sql("update app_user set failed_logins = 0, locked_until = null where id = :id")
                .param("id", user.id())
                .update();
        return new CurrentUser(user.id(), user.workspaceId(), email);
    }

    private static ApiException badCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "The email or password is wrong.");
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private record StoredUser(UUID id, UUID workspaceId, String passwordHash, Timestamp lockedUntil) {}
}

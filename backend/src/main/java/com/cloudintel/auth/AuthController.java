package com.cloudintel.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AccountService accounts;
    private final SecurityContextRepository contexts;

    AuthController(AccountService accounts, SecurityContextRepository contexts) {
        this.accounts = accounts;
        this.contexts = contexts;
    }

    record RegisterRequest(
            @NotBlank(message = "Enter an email address.") @Email(message = "Enter a valid email address.") String email,
            @NotNull(message = "Enter a password.") @Size(min = 10, message = "Use a password of at least 10 characters.")
                    String password) {}

    record LoginRequest(
            @NotBlank(message = "Enter an email address.") String email,
            @NotBlank(message = "Enter a password.") String password) {}

    record UserView(String email) {}

    @PostMapping("/register")
    UserView register(
            @Valid @RequestBody RegisterRequest body, HttpServletRequest request, HttpServletResponse response) {
        return signIn(accounts.register(body.email(), body.password()), request, response);
    }

    @PostMapping("/login")
    UserView login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        return signIn(accounts.login(body.email(), body.password()), request, response);
    }

    @GetMapping("/me")
    UserView me(@AuthenticationPrincipal CurrentUser user) {
        return new UserView(user.email());
    }

    /** Reading the token makes Spring Security set the XSRF-TOKEN cookie. */
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) {
        token.getToken();
    }

    private UserView signIn(CurrentUser user, HttpServletRequest request, HttpServletResponse response) {
        // A new session ID on sign-in prevents session fixation.
        request.getSession(true);
        request.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, List.of()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return new UserView(user.email());
    }
}

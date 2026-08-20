package com.cipherdrop.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Map;

/**
 * Register and login endpoints. On success, login returns a JWT the client
 * attaches to uploads.
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserStore userStore;
    private final TokenService tokenService;

    public AuthController(UserStore userStore, TokenService tokenService) {
        this.userStore = userStore;
        this.tokenService = tokenService;
    }

    public record Credentials(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 6, message = "password must be at least 6 characters") String password) {
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody Credentials body) {
        if (!userStore.register(body.email(), body.password())) {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                    HttpStatus.CONFLICT, "An account with that email already exists");
            pd.setTitle("Email taken");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(pd);
        }
        String token = tokenService.issueFor(body.email());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("token", token, "email", body.email().trim().toLowerCase()));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody Credentials body) {
        if (!userStore.matches(body.email(), body.password())) {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                    HttpStatus.UNAUTHORIZED, "Invalid email or password");
            pd.setTitle("Login failed");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(pd);
        }
        String token = tokenService.issueFor(body.email());
        return ResponseEntity.ok(Map.of("token", token, "email", body.email().trim().toLowerCase()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .orElse("Invalid request");
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        pd.setTitle("Invalid input");
        return pd;
    }
}

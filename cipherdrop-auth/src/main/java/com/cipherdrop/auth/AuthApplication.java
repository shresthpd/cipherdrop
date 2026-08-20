package com.cipherdrop.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Auth Service &mdash; simple register/login that issues JWTs.
 *
 * The token's subject is the user's email, which the gateway validates and the
 * rest of the system uses to notify the uploader. Intentionally minimal: an
 * in-memory user store, BCrypt password hashing, HS256 tokens.
 */
@SpringBootApplication
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}

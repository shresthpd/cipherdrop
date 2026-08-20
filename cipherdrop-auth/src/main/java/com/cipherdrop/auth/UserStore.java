package com.cipherdrop.auth;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory user store (email &rarr; bcrypt hash). Simple by design; a real
 * deployment would persist users in a database. Users reset on restart.
 */
@Component
public class UserStore {

    private final Map<String, String> usersByEmail = new ConcurrentHashMap<>();
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    /** Registers a new user. Returns false if the email is already taken. */
    public boolean register(String email, String rawPassword) {
        String key = normalize(email);
        return usersByEmail.putIfAbsent(key, encoder.encode(rawPassword)) == null;
    }

    /** Returns true if the email exists and the password matches. */
    public boolean matches(String email, String rawPassword) {
        String hash = usersByEmail.get(normalize(email));
        return hash != null && encoder.matches(rawPassword, hash);
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}

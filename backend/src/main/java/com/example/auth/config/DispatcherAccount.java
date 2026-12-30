package com.example.auth.config;

import com.example.auth.user.User;
import com.example.auth.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DispatcherAccount implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String password;

    public DispatcherAccount(UserRepository users, PasswordEncoder encoder,
                             @Value("${app.dispatcher.password}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.length() < 8 || users.findByUsername("dispatch").isPresent()) {
            return;
        }
        try {
            users.saveAndFlush(new User("dispatch", encoder.encode(password), "DISPATCHER"));
        } catch (DataIntegrityViolationException e) {
            // Another instance created it first.
        }
    }
}

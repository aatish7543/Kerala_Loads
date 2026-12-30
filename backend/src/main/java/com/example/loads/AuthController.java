package com.example.loads;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record Register(
            @NotBlank @Size(min = 3, max = 50) @Pattern(regexp = "[A-Za-z0-9._-]+") String username,
            @NotBlank @Size(min = 8, max = 72) @Pattern(regexp = "[ -~]+") String password,
            @NotBlank @Size(max = 80) String name,
            @NotBlank @Pattern(regexp = "\\+?[0-9]{10,15}") String phone,
            @NotBlank String homeTown,
            @NotNull @Pattern(regexp = "CUSTOMER|DRIVER") String role,
            @Pattern(regexp = "dry|frozen|chilled|pharma|hazard") String bodyType,
            @DecimalMin("0.5") @DecimalMax("40") Double capacityTonnes) {}
    public record Login(@NotBlank @Size(max = 50) String username, @NotBlank @Size(max = 72) String password) {}
    public record Token(String accessToken, String tokenType, long expiresIn, String role) {}
    private record Account(long id, String passwordHash, String role) {}

    private final JdbcClient db;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final Duration expiry;
    private final String issuer;

    public AuthController(JdbcClient db, PasswordEncoder passwords, JwtEncoder jwt,
                          @Value("${app.jwt.expiration}") Duration expiry, @Value("${app.jwt.issuer}") String issuer) {
        this.db = db;
        this.passwords = passwords;
        this.jwt = jwt;
        this.expiry = expiry;
        this.issuer = issuer;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void register(@Valid @RequestBody Register r) {
        if (r.username().equalsIgnoreCase("dispatch"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
        boolean driver = r.role().equals("DRIVER");
        if (driver && (r.bodyType() == null || r.capacityTonnes() == null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Drivers need bodyType and capacityTonnes");
        if (db.sql("SELECT count(*) FROM towns WHERE id = ?").param(r.homeTown()).query(Integer.class).single() == 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown town");
        long id = db.sql("INSERT INTO users (username, password_hash, role, name, phone, home_town_id) VALUES (?,?,?,?,?,?) RETURNING id")
                .params(r.username().toLowerCase(Locale.ROOT), passwords.encode(r.password()), r.role(), r.name(), r.phone(), r.homeTown())
                .query(Long.class).single();
        if (driver) db.sql("INSERT INTO trucks (driver_id, body_type, capacity_t) VALUES (?,?,?)")
                .params(id, r.bodyType(), r.capacityTonnes()).update();
    }

    @PostMapping("/login")
    public Token login(@Valid @RequestBody Login r) {
        var account = db.sql("SELECT id, password_hash, role FROM users WHERE username = ?")
                .param(r.username().toLowerCase(Locale.ROOT)).query(Account.class).optional()
                .filter(a -> passwords.matches(r.password(), a.passwordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(String.valueOf(account.id()))
                .issuedAt(now).expiresAt(now.plus(expiry))
                .claim("roles", List.of("ROLE_" + account.role())).build();
        String token = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Token(token, "Bearer", expiry.toSeconds(), account.role());
    }
}

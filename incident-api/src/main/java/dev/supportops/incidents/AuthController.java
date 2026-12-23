package dev.supportops.incidents;

import dev.supportops.security.SecurityConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final JdbcTemplate db;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final String dummyHash;

    AuthController(JdbcTemplate db, PasswordEncoder passwords, JwtEncoder encoder) {
        this.db = db; this.passwords = passwords; this.encoder = encoder;
        this.dummyHash = passwords.encode(java.util.UUID.randomUUID().toString());
    }
    record Login(@NotBlank @Size(max=64) String username, @NotBlank @Size(max=72) String password) {}
    record User(String username, String role) {}
    record Credentials(String username, String hash, String role) {}
    record CreateUser(@NotBlank @Pattern(regexp="[a-z0-9][a-z0-9_-]{2,63}") String username,
                      @NotBlank @Size(min=12,max=72) String password,
                      @NotBlank @Pattern(regexp="ANALYST|VIEWER") String role) {}
    record LoginResult(String accessToken, String username, String role, long expiresIn) {}

    @PostMapping("/auth/login")
    public LoginResult login(@Valid @RequestBody Login input) {
        if (input.password().getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        var matches = db.query("SELECT username, password_hash, role_name FROM ops_users WHERE username=?",
            (rs,n) -> new Credentials(rs.getString(1),rs.getString(2),rs.getString(3)), input.username());
        var user = matches.isEmpty() ? null : matches.getFirst();
        boolean valid = passwords.matches(input.password(), user==null?dummyHash:user.hash());
        if (!valid || user==null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(SecurityConfig.ISSUER).subject(user.username())
            .audience(List.of(SecurityConfig.AUDIENCE)).issuedAt(now).expiresAt(now.plusSeconds(1800))
            .claim("roles",List.of(user.role())).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
        return new LoginResult(token,user.username(),user.role(),1800);
    }
    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<User> users() {
        return db.query("SELECT username, role_name FROM ops_users ORDER BY username LIMIT 100",
            (rs,n) -> new User(rs.getString(1),rs.getString(2)));
    }
    @PostMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public User create(@Valid @RequestBody CreateUser input) {
        if(input.password().getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password exceeds BCrypt byte limit");
        try {
            db.update("INSERT INTO ops_users(username,password_hash,role_name) VALUES (?,?,?)",
                input.username(),passwords.encode(input.password()),input.role());
        } catch (DuplicateKeyException e) { throw new ResponseStatusException(HttpStatus.CONFLICT,"User already exists"); }
        return new User(input.username(),input.role());
    }

    @Configuration
    static class Accounts {
        @Bean PasswordEncoder passwords() { return new BCryptPasswordEncoder(10); }
        @Bean ApplicationRunner seedUsers(JdbcTemplate db, PasswordEncoder encoder,
                                        @Value("${ops.demo.password}") String password) {
            return args -> {
                int bytes = password.getBytes(StandardCharsets.UTF_8).length;
                if(bytes<12 || bytes>72) throw new IllegalArgumentException("OPS_DEMO_PASSWORD must be 12–72 bytes");
                for (String role:List.of("ADMIN","ANALYST","VIEWER")) {
                    String name = role.toLowerCase(java.util.Locale.ROOT);
                    if (db.queryForObject("SELECT count(*) FROM ops_users WHERE username=?", Long.class,name)==0)
                        db.update("INSERT INTO ops_users VALUES (?,?,?)",name,encoder.encode(password),role);
                }
            };
        }
    }
}

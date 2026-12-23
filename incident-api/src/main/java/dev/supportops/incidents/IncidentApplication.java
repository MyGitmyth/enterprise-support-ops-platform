package dev.supportops.incidents;

import dev.supportops.security.SecurityConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@EnableCaching
@Import(SecurityConfig.class)
public class IncidentApplication {
    public static void main(String[] args) { SpringApplication.run(IncidentApplication.class, args); }
}

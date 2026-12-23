package dev.supportops.monitor;
import dev.supportops.security.SecurityConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
@SpringBootApplication
@Import(SecurityConfig.class)
public class MonitoringApplication {
    public static void main(String[] args){SpringApplication.run(MonitoringApplication.class,args);}
}

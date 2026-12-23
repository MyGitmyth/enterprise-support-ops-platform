package dev.supportops.monitor;

import java.time.Instant;
import java.util.List;
import dev.supportops.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="ops.jwt.secret=synthetic-test-signing-secret-only-not-live-123456")
@AutoConfigureMockMvc
@AutoConfigureObservability
class MonitorIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    String token(String role,String audience) {
        Instant now=Instant.now();
        var claims=JwtClaimsSet.builder().subject("test-user").issuer(SecurityConfig.ISSUER)
            .audience(List.of(audience)).issuedAt(now).expiresAt(now.plusSeconds(60)).claim("roles",List.of(role)).build();
        return "Bearer "+encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
    }
    @Test void signedTokenRoleAudienceFailureRecoveryAndMetrics() throws Exception {
        String analyst=token("ANALYST",SecurityConfig.AUDIENCE);
        String viewer=token("VIEWER",SecurityConfig.AUDIENCE);
        mvc.perform(get("/api/monitor")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/monitor").header("Authorization",token("ANALYST","wrong"))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/monitor/scenario").header("Authorization",viewer).contentType(MediaType.APPLICATION_JSON)
            .content("{\"scenario\":\"TRANSACTION_TIMEOUT\"}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/monitor/scenario").header("Authorization",analyst).contentType(MediaType.APPLICATION_JSON)
            .content("{\"scenario\":\"TRANSACTION_TIMEOUT\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.snapshot.services[2].status").value("DEGRADED"))
            .andExpect(jsonPath("$.snapshot.transactions[0].status").value("FAILED"));
        mvc.perform(post("/api/monitor/scenario").header("Authorization",analyst).contentType(MediaType.APPLICATION_JSON)
            .content("{\"scenario\":\"RECOVERED\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.snapshot.services[2].status").value("HEALTHY"))
            .andExpect(jsonPath("$.events.length()").value(2));
        mvc.perform(get("/actuator/prometheus").header("Authorization",analyst)).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("supportops_scenario_changes_total")));
    }
}

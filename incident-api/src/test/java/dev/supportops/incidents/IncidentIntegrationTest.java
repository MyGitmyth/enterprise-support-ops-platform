package dev.supportops.incidents;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"ops.jwt.secret=synthetic-test-signing-secret-only-not-live-123456",
    "ops.demo.password=fictional-test-password", "spring.datasource.url=jdbc:h2:mem:incidenttest;MODE=MySQL;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
class IncidentIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    String token(String user) throws Exception {
        var body=mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(java.util.Map.of("username",user,"password","fictional-test-password"))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("accessToken").asText();
    }
    String createJson="""
        {"title":"Synthetic processor timeout","service":"transaction-processor","severity":"P1","description":"Investigate sample failures"}
        """;
    @Test void authorizationLifecycleOptimisticLockAuditAndCache() throws Exception {
        mvc.perform(get("/api/incidents")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/incidents").header("Authorization","Bearer invalid")).andExpect(status().isUnauthorized());
        var viewer="Bearer "+token("viewer");
        var analyst="Bearer "+token("analyst");
        mvc.perform(get("/api/incidents").header("Authorization",viewer)).andExpect(status().isOk());
        mvc.perform(post("/api/incidents").header("Authorization",viewer).contentType(MediaType.APPLICATION_JSON).content(createJson))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/incidents/summary").header("Authorization",analyst)).andExpect(jsonPath("$.active").value(0));
        String result=mvc.perform(post("/api/incidents").header("Authorization",analyst).contentType(MediaType.APPLICATION_JSON).content(createJson))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("OPEN")).andReturn().getResponse().getContentAsString();
        String id=mapper.readTree(result).get("id").asText();
        mvc.perform(get("/api/incidents/summary").header("Authorization",analyst)).andExpect(jsonPath("$.active").value(1));
        mvc.perform(patch("/api/incidents/"+id+"/status").header("Authorization",analyst).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"CLOSED\",\"version\":0,\"note\":\"skip\"}")).andExpect(status().isConflict());
        mvc.perform(patch("/api/incidents/"+id+"/status").header("Authorization",analyst).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"INVESTIGATING\",\"version\":0,\"note\":\"Checking synthetic logs\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(patch("/api/incidents/"+id+"/status").header("Authorization",analyst).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"RESOLVED\",\"version\":0,\"note\":\"stale\"}")).andExpect(status().isConflict());
        mvc.perform(patch("/api/incidents/"+id+"/status").header("Authorization",analyst).contentType(MediaType.APPLICATION_JSON)
            .content("{\"status\":\"RESOLVED\",\"version\":1,\"note\":\"Recovery confirmed\"}")).andExpect(status().isOk());
        mvc.perform(get("/api/incidents/summary").header("Authorization",analyst)).andExpect(jsonPath("$.active").value(0)).andExpect(jsonPath("$.resolved").value(1));
        mvc.perform(get("/api/incidents/"+id+"/audit").header("Authorization",viewer))
            .andExpect(jsonPath("$.length()").value(3)).andExpect(jsonPath("$[2].actor").value("analyst"));
    }
    @Test void validationUserManagementAndBadCredentials() throws Exception {
        String admin="Bearer "+token("admin"),viewer="Bearer "+token("viewer");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users").header("Authorization",viewer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization",admin)).andExpect(status().isOk()).andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        mvc.perform(post("/api/users").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"new_viewer\",\"password\":\"synthetic-password\",\"role\":\"VIEWER\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("VIEWER"));
        mvc.perform(post("/api/incidents").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
    }
}

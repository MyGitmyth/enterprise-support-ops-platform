package dev.supportops.incidents;

import dev.supportops.core.IncidentStatus;
import jakarta.validation.constraints.*;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IncidentService {
    enum Severity { P1, P2, P3, P4 }
    public record Incident(String id, String title, String service, Severity severity, IncidentStatus status,
                           String description, String owner, long version, Instant createdAt, Instant updatedAt) {}
    public record Audit(String id, String actor, String action, String note, Instant occurredAt) {}
    public record Create(@NotBlank @Size(max=160) String title,
        @NotBlank @Pattern(regexp="incident-api|identity|transaction-processor|redis-cache") String service,
        @NotNull Severity severity, @NotBlank @Size(max=2000) String description) {}
    public record Transition(@NotNull IncidentStatus status, @NotNull @PositiveOrZero Long version,
        @NotBlank @Size(max=1000) String note) {}

    private final JdbcTemplate db;
    IncidentService(JdbcTemplate db) {this.db=db;}

    static Incident map(ResultSet r,int n) throws SQLException {
        return new Incident(r.getString("id"), r.getString("title"), r.getString("service"),
            Severity.valueOf(r.getString("severity")),IncidentStatus.valueOf(r.getString("status")),
            r.getString("description"),r.getString("owner_name"),r.getLong("version"),
            r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant());
    }
    public List<Incident> list(int limit,int offset) {
        return db.query("SELECT * FROM incidents ORDER BY created_at DESC,id LIMIT ? OFFSET ?", IncidentService::map,limit,offset);
    }
    public Incident get(String id) {
        return db.query("SELECT * FROM incidents WHERE id=?",IncidentService::map,id).stream().findFirst()
            .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Incident not found"));
    }
    public List<Audit> audit(String id) {
        get(id);
        return db.query("SELECT id,actor,action_name,note,occurred_at FROM audit_events WHERE incident_id=? ORDER BY occurred_at,id",
            (r,n)->new Audit(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getTimestamp(5).toInstant()),id);
    }
    @Transactional
    public Incident create(Create c,String actor) {
        String id=UUID.randomUUID().toString();
        Timestamp now=Timestamp.from(Instant.now());
        db.update("INSERT INTO incidents (id,title,service,severity,status,description,owner_name,version,created_at,updated_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
            id,c.title().trim(),c.service(),c.severity().name(),"OPEN",c.description().trim(),actor,0L,now,now);
        record(id,actor,"CREATED","Incident reported",now);
        return get(id);
    }
    @Transactional
    public Incident transition(String id,Transition t,String actor) {
        var current=get(id);
        if(current.version()!=t.version())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Stale incident version; reload");
        try {current.status().transitionTo(t.status());}
        catch(IllegalStateException ex){throw new ResponseStatusException(HttpStatus.CONFLICT,"Invalid incident transition");}
        Timestamp now=Timestamp.from(Instant.now());
        int changed=db.update("UPDATE incidents SET status=?,version=version+1,updated_at=? WHERE id=? AND version=?",
            t.status().name(),now,id,t.version());
        if(changed!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Stale incident version; reload");
        record(id,actor,current.status()+"_TO_"+t.status(),t.note().trim(),now);
        return get(id);
    }
    private void record(String incidentId,String actor,String action,String note,Timestamp now) {
        db.update("INSERT INTO audit_events VALUES (?,?,?,?,?,?)",UUID.randomUUID().toString(),incidentId,actor,action,note,now);
    }
    @Cacheable("summary")
    public Map<String,Long> summary() {
        Map<String,Long> result=new LinkedHashMap<>();
        result.put("active",db.queryForObject("SELECT count(*) FROM incidents WHERE status IN ('OPEN','INVESTIGATING')",Long.class));
        result.put("critical",db.queryForObject("SELECT count(*) FROM incidents WHERE severity='P1' AND status IN ('OPEN','INVESTIGATING')",Long.class));
        result.put("resolved",db.queryForObject("SELECT count(*) FROM incidents WHERE status IN ('RESOLVED','CLOSED')",Long.class));
        return result;
    }
}

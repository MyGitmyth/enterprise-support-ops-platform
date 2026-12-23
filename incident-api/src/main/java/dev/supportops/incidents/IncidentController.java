package dev.supportops.incidents;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {
    private final IncidentService service;
    IncidentController(IncidentService service){this.service=service;}
    @GetMapping
    public List<IncidentService.Incident> list(@RequestParam(defaultValue="100") @Min(1) @Max(100) int limit,
                                      @RequestParam(defaultValue="0") @Min(0) @Max(10000) int offset) {
        return service.list(limit,offset);
    }
    @GetMapping("/summary")
    public Map<String,Long> summary(){return service.summary();}
    @GetMapping("/{id}")
    public IncidentService.Incident get(@PathVariable String id){return service.get(id);}
    @GetMapping("/{id}/audit")
    public List<IncidentService.Audit> audit(@PathVariable String id){return service.audit(id);}
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','ANALYST')")
    @CacheEvict(value="summary",allEntries=true)
    public IncidentService.Incident create(@Valid @RequestBody IncidentService.Create input,Principal p){
        return service.create(input,p.getName());
    }
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','ANALYST')")
    @CacheEvict(value="summary",allEntries=true)
    public IncidentService.Incident transition(@PathVariable String id,@Valid @RequestBody IncidentService.Transition input,Principal p){
        return service.transition(id,input,p.getName());
    }
}

package dev.supportops.monitor;
import dev.supportops.core.ServiceHealth;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.security.Principal;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/monitor")
public class MonitorController {
    private static final Logger log=LoggerFactory.getLogger(MonitorController.class);
    private final MeterRegistry metrics;
    private ServiceHealth.Scenario scenario=ServiceHealth.Scenario.HEALTHY;
    private final Deque<Event> events=new ArrayDeque<>();
    MonitorController(MeterRegistry metrics){this.metrics=metrics;}
    record Change(@NotNull ServiceHealth.Scenario scenario){}
    record Event(Instant timestamp,String actor,ServiceHealth.Scenario scenario,String detail){}
    record View(String mode,ServiceHealth.Snapshot snapshot,List<Event> events){}

    @GetMapping
    public synchronized View view(){return new View("SYNTHETIC_FAULT_LAB",ServiceHealth.snapshot(scenario),List.copyOf(events));}

    @PostMapping("/scenario")
    @PreAuthorize("hasAnyRole('ADMIN','ANALYST')")
    public synchronized View select(@Valid @RequestBody Change input,Principal p){
        scenario=input.scenario();
        String detail=switch(scenario){
            case HEALTHY -> "Synthetic baseline restored";
            case TRANSACTION_TIMEOUT -> "Synthetic dependency timeout; failed and retrying examples generated";
            case RECOVERED -> "Synthetic dependency recovery; health restored";
        };
        events.addFirst(new Event(Instant.now(),p.getName(),scenario,detail));
        if(events.size()>100)events.removeLast();
        metrics.counter("supportops.scenario.changes","scenario",scenario.name()).increment();
        log.info("synthetic_scenario={} actor={}",scenario,p.getName());
        return view();
    }
}

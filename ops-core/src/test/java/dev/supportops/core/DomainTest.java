package dev.supportops.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DomainTest {
    @Test void lifecycle() {
        assertEquals(IncidentStatus.INVESTIGATING, IncidentStatus.OPEN.transitionTo(IncidentStatus.INVESTIGATING));
        assertEquals(IncidentStatus.RESOLVED, IncidentStatus.INVESTIGATING.transitionTo(IncidentStatus.RESOLVED));
        assertEquals(IncidentStatus.CLOSED, IncidentStatus.RESOLVED.transitionTo(IncidentStatus.CLOSED));
        assertEquals(IncidentStatus.INVESTIGATING, IncidentStatus.RESOLVED.transitionTo(IncidentStatus.INVESTIGATING));
        assertThrows(IllegalStateException.class, () -> IncidentStatus.OPEN.transitionTo(IncidentStatus.CLOSED));
        assertThrows(IllegalStateException.class, () -> IncidentStatus.CLOSED.transitionTo(IncidentStatus.OPEN));
    }
    @Test void simulatedFailureAndRecovery() {
        var degraded = ServiceHealth.snapshot(ServiceHealth.Scenario.TRANSACTION_TIMEOUT);
        assertEquals("DEGRADED", degraded.services().get(2).status());
        assertEquals("FAILED", degraded.transactions().getFirst().status());
        var recovered = ServiceHealth.snapshot(ServiceHealth.Scenario.RECOVERED);
        assertEquals("HEALTHY", recovered.services().get(2).status());
        assertEquals("SUCCESS", recovered.transactions().getFirst().status());
    }
}

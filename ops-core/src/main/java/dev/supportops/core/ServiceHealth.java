package dev.supportops.core;

import java.util.List;

/** Repeatable fictional health inputs. These are not live measurements. */
public final class ServiceHealth {
    private ServiceHealth() {}
    public enum Scenario { HEALTHY, TRANSACTION_TIMEOUT, RECOVERED }
    public record Service(String name, String status, int latencyMs, double errorRate) {}
    public record Transaction(String id, String service, String status, int durationMs, String detail) {}
    public record Snapshot(Scenario scenario, List<Service> services, List<Transaction> transactions) {}
    public static Snapshot snapshot(Scenario scenario) {
        boolean degraded = scenario == Scenario.TRANSACTION_TIMEOUT;
        return new Snapshot(scenario, List.of(
            new Service("incident-api", "HEALTHY", 36, 0.0),
            new Service("identity", "HEALTHY", 48, 0.1),
            new Service("transaction-processor", degraded ? "DEGRADED" : "HEALTHY", degraded ? 1540 : 85, degraded ? 12.4 : 0.2),
            new Service("redis-cache", "HEALTHY", 4, 0.0)
        ), List.of(
            new Transaction("TX-10481", "transaction-processor", degraded ? "FAILED" : "SUCCESS", degraded ? 2100 : 80, degraded ? "Synthetic downstream timeout" : "Simulated processing ok"),
            new Transaction("TX-10482", "transaction-processor", degraded ? "RETRYING" : "SUCCESS", degraded ? 1490 : 91, degraded ? "Synthetic retry queued" : "Simulated processing ok"),
            new Transaction("TX-10483", "identity", "SUCCESS", 48, "Simulated validation ok")
        ));
    }
}

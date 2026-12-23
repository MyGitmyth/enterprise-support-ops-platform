package dev.supportops.core;

import java.util.Set;

/** Explicit incident lifecycle, independent of web or persistence adapters. */
public enum IncidentStatus {
    OPEN, INVESTIGATING, RESOLVED, CLOSED;

    public Set<IncidentStatus> allowedNext() {
        return switch (this) {
            case OPEN -> Set.of(INVESTIGATING);
            case INVESTIGATING -> Set.of(RESOLVED);
            case RESOLVED -> Set.of(CLOSED, INVESTIGATING);
            case CLOSED -> Set.of();
        };
    }

    public IncidentStatus transitionTo(IncidentStatus target) {
        if (!allowedNext().contains(target))
            throw new IllegalStateException("Invalid incident transition: " + this + " -> " + target);
        return target;
    }
}

package com.garagedesk.appointment;

import java.util.Set;

/** Lifecycle of a job in the workshop. Transitions are explicit so the UI can't skip steps. */
public enum AppointmentStatus {
    SCHEDULED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED;

    public Set<AppointmentStatus> next() {
        return switch (this) {
            case SCHEDULED -> Set.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> Set.of(COMPLETED);
            case COMPLETED, CANCELLED -> Set.of();
        };
    }

    public boolean canMoveTo(AppointmentStatus target) {
        return next().contains(target);
    }

    /** Whether an appointment in this status still occupies a service bay. */
    public boolean occupiesBay() {
        return this == SCHEDULED || this == IN_PROGRESS;
    }
}

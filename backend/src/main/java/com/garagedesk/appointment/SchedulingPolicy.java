package com.garagedesk.appointment;

import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.WorkshopProperties;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import org.springframework.stereotype.Component;

/**
 * Pure booking rules, kept free of persistence so they can be unit-tested exhaustively.
 * Times arrive as instants and are judged in the workshop's own time zone (DST-safe).
 */
@Component
public class SchedulingPolicy {

    static final Duration MIN_DURATION = Duration.ofMinutes(15);
    static final Duration SLOT = Duration.ofMinutes(15);

    private final WorkshopProperties workshop;
    private final Clock clock;

    public SchedulingPolicy(WorkshopProperties workshop, Clock clock) {
        this.workshop = workshop;
        this.clock = clock;
    }

    public void checkSlot(Instant start, Instant end) {
        if (!end.isAfter(start)) {
            throw rule("invalid-range", "The appointment must end after it starts");
        }
        if (Duration.between(start, end).compareTo(MIN_DURATION) < 0) {
            throw rule("too-short", "Appointments last at least " + MIN_DURATION.toMinutes() + " minutes");
        }
        if (!start.isAfter(clock.instant())) {
            throw rule("in-the-past", "Appointments cannot be booked in the past");
        }
        ZonedDateTime localStart = start.atZone(workshop.zone());
        ZonedDateTime localEnd = end.atZone(workshop.zone());
        if (localStart.getMinute() % SLOT.toMinutes() != 0 || localStart.getSecond() != 0) {
            throw rule("not-on-slot", "Appointments start on 15-minute slots");
        }
        if (!localStart.toLocalDate().equals(localEnd.toLocalDate())) {
            throw rule("spans-days", "An appointment must start and end on the same day");
        }
        DayOfWeek day = localStart.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            throw rule("closed-day", "The workshop is closed at weekends");
        }
        if (localStart.toLocalTime().isBefore(workshop.opensAt())
                || localEnd.toLocalTime().isAfter(workshop.closesAt())) {
            throw rule("outside-hours",
                    "Opening hours are " + workshop.opensAt() + "-" + workshop.closesAt());
        }
    }

    public void checkCapacity(long overlappingAppointments) {
        if (overlappingAppointments >= workshop.bays()) {
            throw rule("no-bay-available",
                    "All " + workshop.bays() + " service bays are taken in that time range");
        }
    }

    private static BusinessRuleException rule(String code, String message) {
        return new BusinessRuleException(code, message);
    }
}

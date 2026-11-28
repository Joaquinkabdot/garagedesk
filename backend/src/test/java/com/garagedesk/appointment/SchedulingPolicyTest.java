package com.garagedesk.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.WorkshopProperties;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SchedulingPolicyTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    // Monday 23 November 2026, 07:00 in Madrid.
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-23T06:00:00Z"), ZoneOffset.UTC);

    private final SchedulingPolicy policy = new SchedulingPolicy(new WorkshopProperties(MADRID, 2,
            LocalTime.of(8, 0), LocalTime.of(19, 0), new BigDecimal("0.21"), new BigDecimal("1.35")), CLOCK);

    private static Instant madrid(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(MADRID).toInstant();
    }

    @Test
    void acceptsAWeekdaySlotInsideOpeningHours() {
        assertThatCode(() -> policy.checkSlot(madrid("2026-11-23T08:00"), madrid("2026-11-23T19:00")))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource({
            "2026-11-23T10:00, 2026-11-23T10:00, invalid-range",
            "2026-11-23T10:00, 2026-11-23T10:10, too-short",
            "2026-11-20T10:00, 2026-11-20T11:00, in-the-past",
            "2026-11-23T10:05, 2026-11-23T11:00, not-on-slot",
            "2026-11-23T18:00, 2026-11-24T09:00, spans-days",
            "2026-11-28T10:00, 2026-11-28T11:00, closed-day",
            "2026-11-23T07:30, 2026-11-23T09:00, outside-hours",
            "2026-11-23T18:00, 2026-11-23T19:15, outside-hours"})
    void rejectsSlotsThatBreakAWorkshopRule(String start, String end, String code) {
        assertThatThrownBy(() -> policy.checkSlot(madrid(start), madrid(end)))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    @Test
    void openingHoursFollowLocalTimeAcrossDaylightSavingChanges() {
        // 30 March 2026 is the Monday after the switch to CEST (UTC+2): 08:00 local is 06:00Z.
        var clock = Clock.fixed(Instant.parse("2026-03-01T00:00:00Z"), ZoneOffset.UTC);
        var summerPolicy = new SchedulingPolicy(new WorkshopProperties(MADRID, 2, LocalTime.of(8, 0),
                LocalTime.of(19, 0), new BigDecimal("0.21"), BigDecimal.ONE), clock);

        assertThatCode(() -> summerPolicy.checkSlot(Instant.parse("2026-03-30T06:00:00Z"),
                Instant.parse("2026-03-30T07:00:00Z"))).doesNotThrowAnyException();
    }

    @Test
    void capacityIsTheNumberOfBays() {
        assertThatCode(() -> policy.checkCapacity(1)).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.checkCapacity(2)).hasMessageContaining("2 service bays");
    }

    @Test
    void statusMachineOnlyAllowsForwardMoves() {
        assertThat(AppointmentStatus.SCHEDULED.canMoveTo(AppointmentStatus.IN_PROGRESS)).isTrue();
        assertThat(AppointmentStatus.SCHEDULED.canMoveTo(AppointmentStatus.COMPLETED)).isFalse();
        assertThat(AppointmentStatus.COMPLETED.next()).isEmpty();
        assertThat(AppointmentStatus.CANCELLED.occupiesBay()).isFalse();
    }
}

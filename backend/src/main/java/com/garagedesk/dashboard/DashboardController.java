package com.garagedesk.dashboard;

import com.garagedesk.appointment.AppointmentDtos.AppointmentView;
import com.garagedesk.appointment.AppointmentRepository;
import com.garagedesk.appointment.AppointmentService;
import com.garagedesk.appointment.AppointmentStatus;
import com.garagedesk.common.WorkshopProperties;
import com.garagedesk.inventory.PartRepository;
import com.garagedesk.invoice.InvoiceRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Dashboard")
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final AppointmentService appointmentService;
    private final AppointmentRepository appointments;
    private final InvoiceRepository invoices;
    private final PartRepository parts;
    private final WorkshopProperties workshop;
    private final Clock clock;

    public DashboardController(AppointmentService appointmentService, AppointmentRepository appointments,
                               InvoiceRepository invoices, PartRepository parts, WorkshopProperties workshop,
                               Clock clock) {
        this.appointmentService = appointmentService;
        this.appointments = appointments;
        this.invoices = invoices;
        this.parts = parts;
        this.workshop = workshop;
        this.clock = clock;
    }

    @Operation(summary = "Today's schedule and the numbers reception looks at every morning")
    @GetMapping
    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        LocalDate today = LocalDate.now(clock.withZone(workshop.zone()));
        LocalDate scheduleDay = today;
        while (scheduleDay.getDayOfWeek() == DayOfWeek.SATURDAY || scheduleDay.getDayOfWeek() == DayOfWeek.SUNDAY) {
            scheduleDay = scheduleDay.plusDays(1);
        }
        return new Dashboard(today, scheduleDay, appointmentService.between(scheduleDay, scheduleDay),
                appointments.countByStatus(AppointmentStatus.IN_PROGRESS),
                invoices.revenueBetween(today.withDayOfMonth(1), today),
                parts.countLowStock(), workshop.bays());
    }

    /** {@code scheduleDay} is today, or the next opening day when the workshop is closed today. */
    public record Dashboard(LocalDate date, LocalDate scheduleDay, List<AppointmentView> schedule, long inProgress,
                            BigDecimal revenueMonthToDate, long lowStockParts, int bays) {
    }
}

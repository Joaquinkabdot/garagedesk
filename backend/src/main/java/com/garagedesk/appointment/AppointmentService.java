package com.garagedesk.appointment;

import com.garagedesk.appointment.AppointmentDtos.AppointmentRequest;
import com.garagedesk.appointment.AppointmentDtos.AppointmentView;
import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.NotFoundException;
import com.garagedesk.common.WorkshopProperties;
import com.garagedesk.customer.CustomerService;
import com.garagedesk.customer.Vehicle;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AppointmentService {

    private static final Set<AppointmentStatus> ACTIVE =
            EnumSet.of(AppointmentStatus.SCHEDULED, AppointmentStatus.IN_PROGRESS);

    private final AppointmentRepository appointments;
    private final CustomerService customers;
    private final SchedulingPolicy policy;
    private final WorkshopProperties workshop;
    private final JdbcTemplate jdbc;

    public AppointmentService(AppointmentRepository appointments, CustomerService customers,
                              SchedulingPolicy policy, WorkshopProperties workshop, JdbcTemplate jdbc) {
        this.appointments = appointments;
        this.customers = customers;
        this.policy = policy;
        this.workshop = workshop;
        this.jdbc = jdbc;
    }

    public AppointmentView book(AppointmentRequest request) {
        policy.checkSlot(request.startsAt(), request.endsAt());
        Vehicle vehicle = customers.findVehicle(request.vehicleId());

        // Serialize bookings for the same day: without this, two receptionists could both see a free
        // bay and both insert. A transaction-scoped advisory lock is released on commit/rollback.
        LocalDate day = request.startsAt().atZone(workshop.zone()).toLocalDate();
        jdbc.queryForObject("select 1 from pg_advisory_xact_lock(?)", Integer.class, day.toEpochDay());

        if (appointments.countOverlappingForVehicle(vehicle.getId(), request.startsAt(), request.endsAt(), ACTIVE) > 0) {
            throw new BusinessRuleException("vehicle-double-booked",
                    "Vehicle " + vehicle.getPlate() + " already has an appointment in that time range");
        }
        policy.checkCapacity(appointments.countOverlapping(request.startsAt(), request.endsAt(), ACTIVE));

        Appointment saved = appointments.save(new Appointment(vehicle, request.startsAt(), request.endsAt(),
                request.serviceType(), request.notes()));
        return AppointmentView.of(saved);
    }

    @Transactional(readOnly = true)
    public List<AppointmentView> between(LocalDate from, LocalDate toInclusive) {
        Instant start = from.atStartOfDay(workshop.zone()).toInstant();
        Instant end = toInclusive.plusDays(1).atStartOfDay(workshop.zone()).toInstant();
        return appointments.findByStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAt(start, end)
                .stream().map(AppointmentView::of).toList();
    }

    @Transactional(readOnly = true)
    public AppointmentView get(long id) {
        return AppointmentView.of(find(id));
    }

    public AppointmentView changeStatus(long id, AppointmentStatus status) {
        Appointment appointment = find(id);
        appointment.moveTo(status);
        return AppointmentView.of(appointment);
    }

    public Appointment find(long id) {
        return appointments.findById(id).orElseThrow(() -> new NotFoundException("Appointment", id));
    }
}

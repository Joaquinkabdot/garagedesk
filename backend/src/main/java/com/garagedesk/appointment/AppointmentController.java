package com.garagedesk.appointment;

import com.garagedesk.appointment.AppointmentDtos.AppointmentRequest;
import com.garagedesk.appointment.AppointmentDtos.AppointmentView;
import com.garagedesk.appointment.AppointmentDtos.StatusChange;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@Tag(name = "Appointments")
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private static final int MAX_RANGE_DAYS = 62;

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @Operation(summary = "Appointments starting between two dates (inclusive, workshop time zone)")
    @GetMapping
    public List<AppointmentView> list(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "'to' must be on or after 'from' and at most " + MAX_RANGE_DAYS + " days later");
        }
        return service.between(from, to);
    }

    @GetMapping("/{id}")
    public AppointmentView get(@PathVariable long id) {
        return service.get(id);
    }

    @Operation(summary = "Book a vehicle into a free service bay")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentView book(@Valid @RequestBody AppointmentRequest request) {
        return service.book(request);
    }

    @Operation(summary = "Move an appointment through SCHEDULED -> IN_PROGRESS -> COMPLETED (or CANCELLED)")
    @PatchMapping("/{id}/status")
    public AppointmentView changeStatus(@PathVariable long id, @Valid @RequestBody StatusChange change) {
        return service.changeStatus(id, change.status());
    }
}

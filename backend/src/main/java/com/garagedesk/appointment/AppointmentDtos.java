package com.garagedesk.appointment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class AppointmentDtos {

    private AppointmentDtos() {
    }

    public record AppointmentRequest(
            @NotNull Long vehicleId,
            @NotNull Instant startsAt,
            @NotNull Instant endsAt,
            @NotNull ServiceType serviceType,
            @Size(max = 1000) String notes) {
    }

    public record StatusChange(@NotNull AppointmentStatus status) {
    }

    public record AppointmentView(Long id, Long vehicleId, String plate, String vehicle, Long customerId,
                                  String customerName, String customerPhone, Instant startsAt, Instant endsAt,
                                  ServiceType serviceType, String notes, AppointmentStatus status) {

        static AppointmentView of(Appointment a) {
            var v = a.getVehicle();
            var c = v.getOwner();
            return new AppointmentView(a.getId(), v.getId(), v.getPlate(), v.getMake() + " " + v.getModel(),
                    c.getId(), c.getFullName(), c.getPhone(), a.getStartsAt(), a.getEndsAt(),
                    a.getServiceType(), a.getNotes(), a.getStatus());
        }
    }
}

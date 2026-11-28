package com.garagedesk.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record CustomerRequest(
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Pattern(regexp = "^[+0-9 ]{9,20}$", message = "must be a phone number") String phone,
            @Email @Size(max = 160) String email,
            @Pattern(regexp = "^[0-9A-Za-z]{9}$", message = "must be a 9-character NIF/CIF/NIE") String taxId) {
    }

    public record VehicleRequest(
            @NotBlank @Pattern(regexp = "^[0-9A-Za-z\\s-]{4,12}$", message = "must be a licence plate") String plate,
            @NotBlank @Size(max = 60) String make,
            @NotBlank @Size(max = 60) String model,
            @Min(1950) @Max(2100) Integer modelYear,
            @Pattern(regexp = "^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$", message = "must be a 17-character VIN") String vin) {
    }

    public record VehicleView(Long id, String plate, String make, String model, Integer modelYear, String vin,
                              Long customerId, String customerName) {

        static VehicleView of(Vehicle v) {
            return new VehicleView(v.getId(), v.getPlate(), v.getMake(), v.getModel(), v.getModelYear(),
                    v.getVin(), v.getOwner().getId(), v.getOwner().getFullName());
        }
    }

    public record CustomerView(Long id, String fullName, String phone, String email, String taxId,
                               List<VehicleView> vehicles) {

        static CustomerView of(Customer c) {
            return new CustomerView(c.getId(), c.getFullName(), c.getPhone(), c.getEmail(), c.getTaxId(),
                    c.getVehicles().stream().map(VehicleView::of).toList());
        }
    }
}

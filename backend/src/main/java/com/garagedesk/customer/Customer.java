package com.garagedesk.customer;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customer")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String phone;

    private String email;

    @Column(name = "tax_id")
    private String taxId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "owner", cascade = CascadeType.ALL)
    @OrderBy("plate")
    private List<Vehicle> vehicles = new ArrayList<>();

    protected Customer() {
    }

    public Customer(String fullName, String phone, String email, String taxId) {
        update(fullName, phone, email, taxId);
    }

    public void update(String fullName, String phone, String email, String taxId) {
        this.fullName = fullName.trim();
        this.phone = phone.trim();
        this.email = email;
        this.taxId = taxId == null ? null : taxId.trim().toUpperCase();
    }

    public Vehicle addVehicle(String plate, String make, String model, Integer modelYear, String vin) {
        Vehicle vehicle = new Vehicle(this, plate, make, model, modelYear, vin);
        vehicles.add(vehicle);
        return vehicle;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getTaxId() {
        return taxId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Vehicle> getVehicles() {
        return List.copyOf(vehicles);
    }
}

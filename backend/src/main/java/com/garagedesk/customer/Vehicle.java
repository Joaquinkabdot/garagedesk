package com.garagedesk.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Locale;

@Entity
@Table(name = "vehicle")
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer owner;

    @Column(nullable = false, unique = true)
    private String plate;

    @Column(nullable = false)
    private String make;

    @Column(nullable = false)
    private String model;

    @Column(name = "model_year")
    private Integer modelYear;

    private String vin;

    protected Vehicle() {
    }

    Vehicle(Customer owner, String plate, String make, String model, Integer modelYear, String vin) {
        this.owner = owner;
        this.plate = normalizePlate(plate);
        this.make = make.trim();
        this.model = model.trim();
        this.modelYear = modelYear;
        this.vin = vin == null ? null : vin.trim().toUpperCase(Locale.ROOT);
    }

    /** "1234 abc", "1234-ABC" and "1234ABC" are the same Spanish plate. */
    public static String normalizePlate(String plate) {
        return plate.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    public Long getId() {
        return id;
    }

    public Customer getOwner() {
        return owner;
    }

    public String getPlate() {
        return plate;
    }

    public String getMake() {
        return make;
    }

    public String getModel() {
        return model;
    }

    public Integer getModelYear() {
        return modelYear;
    }

    public String getVin() {
        return vin;
    }

    public String displayName() {
        return make + " " + model + " (" + plate + ")";
    }
}

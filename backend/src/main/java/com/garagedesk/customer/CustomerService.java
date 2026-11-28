package com.garagedesk.customer;

import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.NotFoundException;
import com.garagedesk.common.PageResponse;
import com.garagedesk.customer.CustomerDtos.CustomerView;
import com.garagedesk.customer.CustomerDtos.VehicleView;
import com.garagedesk.customer.CustomerDtos.CustomerRequest;
import com.garagedesk.customer.CustomerDtos.VehicleRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepository customers;
    private final VehicleRepository vehicles;

    public CustomerService(CustomerRepository customers, VehicleRepository vehicles) {
        this.customers = customers;
        this.vehicles = vehicles;
    }

    // Views are built inside the transaction: open-in-view is disabled, so lazy associations
    // must be read here rather than in the web layer.

    @Transactional(readOnly = true)
    public PageResponse<CustomerView> search(String query, Pageable pageable) {
        String q = query == null ? "" : query.trim();
        return PageResponse.of(customers.search(q, Vehicle.normalizePlate(q), pageable), CustomerView::of);
    }

    @Transactional(readOnly = true)
    public CustomerView get(long id) {
        return CustomerView.of(find(id));
    }

    public CustomerView create(CustomerRequest request) {
        return CustomerView.of(customers.save(
                new Customer(request.fullName(), request.phone(), request.email(), request.taxId())));
    }

    public CustomerView update(long id, CustomerRequest request) {
        Customer customer = find(id);
        customer.update(request.fullName(), request.phone(), request.email(), request.taxId());
        return CustomerView.of(customer);
    }

    public VehicleView addVehicle(long customerId, VehicleRequest request) {
        Customer customer = find(customerId);
        String plate = Vehicle.normalizePlate(request.plate());
        if (vehicles.existsByPlate(plate)) {
            throw new BusinessRuleException("duplicate-plate", "A vehicle with plate " + plate + " already exists");
        }
        Vehicle vehicle = customer.addVehicle(plate, request.make(), request.model(), request.modelYear(),
                request.vin());
        return VehicleView.of(vehicles.save(vehicle));
    }

    @Transactional(readOnly = true)
    public VehicleView getVehicle(long id) {
        return VehicleView.of(findVehicle(id));
    }

    public Vehicle findVehicle(long id) {
        return vehicles.findById(id).orElseThrow(() -> new NotFoundException("Vehicle", id));
    }

    private Customer find(long id) {
        return customers.findById(id).orElseThrow(() -> new NotFoundException("Customer", id));
    }
}

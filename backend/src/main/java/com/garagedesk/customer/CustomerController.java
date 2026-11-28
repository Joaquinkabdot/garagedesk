package com.garagedesk.customer;

import com.garagedesk.common.PageResponse;
import com.garagedesk.customer.CustomerDtos.CustomerRequest;
import com.garagedesk.customer.CustomerDtos.CustomerView;
import com.garagedesk.customer.CustomerDtos.VehicleRequest;
import com.garagedesk.customer.CustomerDtos.VehicleView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Customers")
@RestController
@RequestMapping("/api")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @Operation(summary = "Search customers by name, phone or plate")
    @GetMapping("/customers")
    public PageResponse<CustomerView> search(@RequestParam(defaultValue = "") String q,
                                             @PageableDefault(size = 20, sort = "fullName", direction = Sort.Direction.ASC)
                                             Pageable pageable) {
        return service.search(q, pageable);
    }

    @GetMapping("/customers/{id}")
    public CustomerView get(@PathVariable long id) {
        return service.get(id);
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerView create(@Valid @RequestBody CustomerRequest request) {
        return service.create(request);
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
    @PutMapping("/customers/{id}")
    public CustomerView update(@PathVariable long id, @Valid @RequestBody CustomerRequest request) {
        return service.update(id, request);
    }

    @PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
    @PostMapping("/customers/{id}/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleView addVehicle(@PathVariable long id, @Valid @RequestBody VehicleRequest request) {
        return service.addVehicle(id, request);
    }

    @GetMapping("/vehicles/{id}")
    public VehicleView vehicle(@PathVariable long id) {
        return service.getVehicle(id);
    }
}

package com.garagedesk.invoice;

import com.garagedesk.common.PageResponse;
import com.garagedesk.invoice.InvoiceDtos.InvoiceSummary;
import com.garagedesk.invoice.InvoiceDtos.InvoiceView;
import com.garagedesk.invoice.InvoiceDtos.IssueInvoiceRequest;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Invoices")
@RestController
@RequestMapping("/api/invoices")
@PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
public class InvoiceController {

    private final InvoiceService service;

    public InvoiceController(InvoiceService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<InvoiceSummary> list(
            @PageableDefault(size = 20, sort = "number", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.list(pageable);
    }

    @GetMapping("/{id}")
    public InvoiceView get(@PathVariable long id) {
        return service.get(id);
    }

    @Operation(summary = "Invoice a completed appointment (labour + parts, consumes stock)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceView issue(@Valid @RequestBody IssueInvoiceRequest request) {
        return service.issue(request);
    }

    @PostMapping("/{id}/payment")
    public InvoiceView markPaid(@PathVariable long id) {
        return service.markPaid(id);
    }
}

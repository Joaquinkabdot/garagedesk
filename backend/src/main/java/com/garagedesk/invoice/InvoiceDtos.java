package com.garagedesk.invoice;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class InvoiceDtos {

    private InvoiceDtos() {
    }

    public record IssueInvoiceRequest(
            @NotNull Long appointmentId,
            @Valid List<LabourLine> labour,
            @Valid List<PartLine> parts) {

        public List<LabourLine> labourLines() {
            return labour == null ? List.of() : labour;
        }

        public List<PartLine> partLines() {
            return parts == null ? List.of() : parts;
        }

        @AssertTrue(message = "an invoice needs at least one line")
        public boolean isNotEmpty() {
            return !labourLines().isEmpty() || !partLines().isEmpty();
        }
    }

    public record LabourLine(
            @NotBlank @Size(max = 200) String description,
            @NotNull @DecimalMin("0.25") @DecimalMax("24") BigDecimal hours,
            @NotNull @DecimalMin("0.00") BigDecimal hourlyRate) {
    }

    public record PartLine(@NotNull Long partId, @NotNull @DecimalMin("0.01") BigDecimal quantity) {
    }

    public record InvoiceSummary(Long id, String number, LocalDate issuedOn, Long customerId, String customerName,
                                 BigDecimal total, InvoiceStatus status) {

        static InvoiceSummary of(Invoice i) {
            return new InvoiceSummary(i.getId(), i.getNumber(), i.getIssuedOn(), i.getCustomer().getId(),
                    i.getCustomer().getFullName(), i.getTotal(), i.getStatus());
        }
    }

    public record InvoiceLineView(int position, LineKind kind, Long partId, String description,
                                  BigDecimal quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    public record InvoiceView(Long id, String number, LocalDate issuedOn, Long appointmentId, Long customerId,
                              String customerName, String customerTaxId, List<InvoiceLineView> lines,
                              BigDecimal subtotal, BigDecimal vatRate, BigDecimal vatAmount, BigDecimal total,
                              InvoiceStatus status, Instant paidAt) {

        static InvoiceView of(Invoice i) {
            var lines = i.getLines().stream().map(l -> new InvoiceLineView(l.getPosition(), l.getKind(),
                    l.getPart() == null ? null : l.getPart().getId(), l.getDescription(), l.quantity(),
                    l.unitPrice(), l.getLineTotal())).toList();
            var c = i.getCustomer();
            return new InvoiceView(i.getId(), i.getNumber(), i.getIssuedOn(),
                    i.getAppointment() == null ? null : i.getAppointment().getId(), c.getId(), c.getFullName(),
                    c.getTaxId(), lines, i.getSubtotal(), i.getVatRate(), i.getVatAmount(), i.getTotal(),
                    i.getStatus(), i.getPaidAt());
        }
    }
}

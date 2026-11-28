package com.garagedesk.invoice;

import com.garagedesk.appointment.Appointment;
import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.Money;
import com.garagedesk.customer.Customer;
import com.garagedesk.inventory.Part;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "invoice")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String number;

    @Column(name = "fiscal_year", nullable = false)
    private int fiscalYear;

    @Column(nullable = false)
    private int sequence;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Column(name = "issued_on", nullable = false)
    private LocalDate issuedOn;

    @Column(nullable = false)
    private BigDecimal subtotal;

    @Column(name = "vat_rate", nullable = false)
    private BigDecimal vatRate;

    @Column(name = "vat_amount", nullable = false)
    private BigDecimal vatAmount;

    @Column(nullable = false)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status = InvoiceStatus.ISSUED;

    @Column(name = "paid_at")
    private Instant paidAt;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<InvoiceLine> lines = new ArrayList<>();

    protected Invoice() {
    }

    Invoice(InvoiceNumber number, Appointment appointment, Customer customer, LocalDate issuedOn,
            BigDecimal vatRate) {
        this.number = number.formatted();
        this.fiscalYear = number.year();
        this.sequence = number.sequence();
        this.appointment = appointment;
        this.customer = customer;
        this.issuedOn = issuedOn;
        this.vatRate = vatRate;
    }

    void addLabour(String description, BigDecimal hours, BigDecimal hourlyRate) {
        lines.add(new InvoiceLine(this, lines.size() + 1, LineKind.LABOUR, null, description, hours,
                Money.of(hourlyRate)));
    }

    void addPart(Part part, BigDecimal quantity) {
        lines.add(new InvoiceLine(this, lines.size() + 1, LineKind.PART, part,
                part.getSku() + " - " + part.getName(), quantity, part.getSalePrice()));
    }

    /** Totals are derived from the lines once, at issue time; an issued invoice is immutable. */
    void computeTotals() {
        InvoiceCalculator.Totals totals = InvoiceCalculator.compute(lines, vatRate);
        this.subtotal = totals.subtotal();
        this.vatAmount = totals.vatAmount();
        this.total = totals.total();
    }

    void markPaid(Instant when) {
        if (status == InvoiceStatus.PAID) {
            throw new BusinessRuleException("already-paid", "Invoice " + number + " is already paid");
        }
        this.status = InvoiceStatus.PAID;
        this.paidAt = when;
    }

    public Long getId() {
        return id;
    }

    public String getNumber() {
        return number;
    }

    public Appointment getAppointment() {
        return appointment;
    }

    public Customer getCustomer() {
        return customer;
    }

    public LocalDate getIssuedOn() {
        return issuedOn;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }

    public BigDecimal getVatAmount() {
        return vatAmount;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public List<InvoiceLine> getLines() {
        return List.copyOf(lines);
    }
}

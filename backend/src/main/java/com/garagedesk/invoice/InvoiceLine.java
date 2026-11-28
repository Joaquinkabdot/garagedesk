package com.garagedesk.invoice;

import com.garagedesk.common.Money;
import com.garagedesk.inventory.Part;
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
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "invoice_line")
public class InvoiceLine implements InvoiceCalculator.Priced {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id")
    private Invoice invoice;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LineKind kind;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "part_id")
    private Part part;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false)
    private BigDecimal lineTotal;

    protected InvoiceLine() {
    }

    InvoiceLine(Invoice invoice, int position, LineKind kind, Part part, String description,
                BigDecimal quantity, BigDecimal unitPrice) {
        this.invoice = invoice;
        this.position = position;
        this.kind = kind;
        this.part = part;
        this.description = description;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = Money.times(unitPrice, quantity);
    }

    public int getPosition() {
        return position;
    }

    public LineKind getKind() {
        return kind;
    }

    public Part getPart() {
        return part;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public BigDecimal quantity() {
        return quantity;
    }

    @Override
    public BigDecimal unitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}

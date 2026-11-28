package com.garagedesk.deliverynote;

import com.garagedesk.deliverynote.extraction.ExtractedDeliveryNote;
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
@Table(name = "delivery_note_line")
public class DeliveryNoteLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "delivery_note_id")
    private DeliveryNote deliveryNote;

    @Column(nullable = false)
    private int position;

    @Column(name = "supplier_sku")
    private String supplierSku;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = false)
    private BigDecimal unitPrice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "matched_part_id")
    private Part matchedPart;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_method", nullable = false)
    private MatchMethod matchMethod;

    @Column(name = "match_confidence", nullable = false)
    private BigDecimal matchConfidence;

    protected DeliveryNoteLine() {
    }

    DeliveryNoteLine(DeliveryNote note, int position, ExtractedDeliveryNote.Line line, PartMatcher.Match match) {
        this.deliveryNote = note;
        this.position = position;
        this.supplierSku = line.supplierSku() == null ? null : line.supplierSku().substring(0,
                Math.min(40, line.supplierSku().length()));
        this.description = line.description().length() > 200 ? line.description().substring(0, 200)
                : line.description();
        this.quantity = line.quantity();
        this.unitPrice = line.unitPrice();
        this.matchedPart = match.part();
        this.matchMethod = match.method();
        this.matchConfidence = match.confidence();
    }

    void assignManually(Part part) {
        this.matchedPart = part;
        this.matchMethod = part == null ? MatchMethod.NONE : MatchMethod.MANUAL;
        this.matchConfidence = part == null ? BigDecimal.ZERO.setScale(3) : BigDecimal.ONE.setScale(3);
    }

    void linkCreatedPart(Part part) {
        this.matchedPart = part;
    }

    public Long getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getSupplierSku() {
        return supplierSku;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public Part getMatchedPart() {
        return matchedPart;
    }

    public MatchMethod getMatchMethod() {
        return matchMethod;
    }

    public BigDecimal getMatchConfidence() {
        return matchConfidence;
    }
}

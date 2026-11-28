package com.garagedesk.deliverynote;

import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.NotFoundException;
import com.garagedesk.deliverynote.extraction.ExtractedDeliveryNote;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "delivery_note")
public class DeliveryNote {

    private static final String WARNING_SEPARATOR = "\n";
    private static final int MAX_WARNINGS_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "supplier_name")
    private String supplierName;

    @Column(name = "supplier_tax_id")
    private String supplierTaxId;

    @Column(name = "note_number")
    private String noteNumber;

    @Column(name = "note_date")
    private LocalDate noteDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryNoteStatus status = DeliveryNoteStatus.DRAFT;

    @Column(name = "extraction_provider", nullable = false)
    private String extractionProvider;

    @Column(name = "source_filename")
    private String sourceFilename;

    private String warnings;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "confirmed_by")
    private String confirmedBy;

    @Version
    private long version;

    @OneToMany(mappedBy = "deliveryNote", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<DeliveryNoteLine> lines = new ArrayList<>();

    protected DeliveryNote() {
    }

    DeliveryNote(ExtractedDeliveryNote extracted, String provider, String sourceFilename) {
        this.supplierName = truncate(extracted.supplierName(), 160);
        this.supplierTaxId = extracted.supplierTaxId();
        this.noteNumber = extracted.noteNumber();
        this.noteDate = extracted.noteDate();
        this.extractionProvider = provider;
        this.sourceFilename = truncate(sourceFilename, 200);
        this.warnings = truncate(String.join(WARNING_SEPARATOR, extracted.warnings()), MAX_WARNINGS_LENGTH);
    }

    void addLine(ExtractedDeliveryNote.Line line, PartMatcher.Match match) {
        lines.add(new DeliveryNoteLine(this, lines.size() + 1, line, match));
    }

    DeliveryNoteLine line(long lineId) {
        return lines.stream().filter(l -> l.getId().equals(lineId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Delivery note line", lineId));
    }

    void ensureDraft() {
        if (status != DeliveryNoteStatus.DRAFT) {
            throw new BusinessRuleException("already-confirmed", "Delivery note " + id + " was already booked into stock");
        }
    }

    void markConfirmed(String user, Instant when) {
        ensureDraft();
        this.status = DeliveryNoteStatus.CONFIRMED;
        this.confirmedBy = user;
        this.confirmedAt = when;
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    public Long getId() {
        return id;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public String getSupplierTaxId() {
        return supplierTaxId;
    }

    public String getNoteNumber() {
        return noteNumber;
    }

    public LocalDate getNoteDate() {
        return noteDate;
    }

    public DeliveryNoteStatus getStatus() {
        return status;
    }

    public String getExtractionProvider() {
        return extractionProvider;
    }

    public String getSourceFilename() {
        return sourceFilename;
    }

    public List<String> getWarnings() {
        return warnings == null || warnings.isEmpty() ? List.of() : Arrays.asList(warnings.split(WARNING_SEPARATOR));
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public String getConfirmedBy() {
        return confirmedBy;
    }

    public List<DeliveryNoteLine> getLines() {
        return List.copyOf(lines);
    }
}

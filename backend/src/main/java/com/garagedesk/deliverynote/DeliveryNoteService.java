package com.garagedesk.deliverynote;

import com.garagedesk.common.BusinessRuleException;
import com.garagedesk.common.Money;
import com.garagedesk.common.NotFoundException;
import com.garagedesk.common.PageResponse;
import com.garagedesk.common.WorkshopProperties;
import com.garagedesk.deliverynote.DeliveryNoteDtos.AiStatus;
import com.garagedesk.deliverynote.DeliveryNoteDtos.DeliveryNoteSummary;
import com.garagedesk.deliverynote.DeliveryNoteDtos.DeliveryNoteView;
import com.garagedesk.deliverynote.extraction.DeliveryNoteExtractor;
import com.garagedesk.deliverynote.extraction.DeliveryNoteSource;
import com.garagedesk.deliverynote.extraction.ExtractedDeliveryNote;
import com.garagedesk.inventory.Part;
import com.garagedesk.inventory.PartRepository;
import java.math.BigDecimal;
import java.time.Clock;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Delivery-note intake: extract (AI or offline parser) -> match against the catalogue -> human review
 * -> confirm, which books the quantities into stock. Extraction runs outside the database transaction
 * because an LLM call can take seconds and must not hold a connection.
 */
@Service
public class DeliveryNoteService {

    private final DeliveryNoteExtractor extractor;
    private final DeliveryNoteRepository notes;
    private final PartRepository parts;
    private final WorkshopProperties workshop;
    private final Clock clock;
    private final DeliveryNoteWriter writer;

    public DeliveryNoteService(DeliveryNoteExtractor extractor, DeliveryNoteRepository notes, PartRepository parts,
                               WorkshopProperties workshop, Clock clock, DeliveryNoteWriter writer) {
        this.extractor = extractor;
        this.notes = notes;
        this.parts = parts;
        this.workshop = workshop;
        this.clock = clock;
        this.writer = writer;
    }

    public AiStatus aiStatus() {
        return new AiStatus(extractor.name(), extractor.supports(
                new DeliveryNoteSource("x.png", "image/png", new byte[0])));
    }

    public DeliveryNoteView ingest(DeliveryNoteSource source) {
        ExtractedDeliveryNote extracted = extractor.extract(source);
        return writer.saveDraft(extracted, extractor.name(), source.filename());
    }

    @Transactional(readOnly = true)
    public PageResponse<DeliveryNoteSummary> list(Pageable pageable) {
        return PageResponse.of(notes.findAllBy(pageable), DeliveryNoteSummary::of);
    }

    @Transactional(readOnly = true)
    public DeliveryNoteView get(long id) {
        return DeliveryNoteView.of(find(id));
    }

    @Transactional
    public DeliveryNoteView assign(long noteId, long lineId, Long partId) {
        DeliveryNote note = find(noteId);
        note.ensureDraft();
        Part part = partId == null ? null
                : parts.findById(partId).orElseThrow(() -> new NotFoundException("Part", partId));
        note.line(lineId).assignManually(part);
        return DeliveryNoteView.of(note);
    }

    /**
     * Books every line into stock. Unmatched lines become new catalogue parts priced with the
     * workshop's default markup, so nothing on the note is silently dropped.
     */
    @Transactional
    public DeliveryNoteView confirm(long id, String user) {
        DeliveryNote note = find(id);
        note.ensureDraft();
        if (note.getSupplierTaxId() != null && note.getNoteNumber() != null
                && notes.existsBySupplierTaxIdAndNoteNumberAndStatus(note.getSupplierTaxId(), note.getNoteNumber(),
                DeliveryNoteStatus.CONFIRMED)) {
            throw new BusinessRuleException("duplicate-delivery-note", "Delivery note " + note.getNoteNumber()
                    + " from " + note.getSupplierTaxId() + " was already booked into stock");
        }
        for (DeliveryNoteLine line : note.getLines()) {
            Part part = line.getMatchedPart();
            if (part == null) {
                part = parts.save(newPartFor(note, line));
                line.linkCreatedPart(part);
            }
            part.receive(line.getQuantity(), line.getUnitPrice());
        }
        note.markConfirmed(user, clock.instant());
        return DeliveryNoteView.of(note);
    }

    @Transactional
    public void discard(long id) {
        DeliveryNote note = find(id);
        note.ensureDraft();
        notes.delete(note);
    }

    private Part newPartFor(DeliveryNote note, DeliveryNoteLine line) {
        String fallback = "DN" + note.getId() + "-" + line.getPosition();
        String sku = line.getSupplierSku() != null ? line.getSupplierSku() : fallback;
        if (parts.findBySkuKey(Part.normalizeSku(sku)).isPresent()) {
            // The reviewer unlinked a line whose reference already exists: keep both parts apart.
            sku = fallback;
        }
        BigDecimal salePrice = Money.of(line.getUnitPrice().multiply(workshop.defaultMarkup()));
        return new Part(sku, line.getDescription(), line.getUnitPrice(), salePrice, BigDecimal.ZERO);
    }

    private DeliveryNote find(long id) {
        return notes.findWithLinesById(id).orElseThrow(() -> new NotFoundException("Delivery note", id));
    }
}

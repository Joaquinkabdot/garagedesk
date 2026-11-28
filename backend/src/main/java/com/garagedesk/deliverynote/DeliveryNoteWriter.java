package com.garagedesk.deliverynote;

import com.garagedesk.deliverynote.DeliveryNoteDtos.DeliveryNoteView;
import com.garagedesk.deliverynote.extraction.ExtractedDeliveryNote;
import com.garagedesk.inventory.Part;
import com.garagedesk.inventory.PartRepository;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Persists an extracted note as a matched draft, in a short transaction of its own. */
@Component
class DeliveryNoteWriter {

    private final DeliveryNoteRepository notes;
    private final PartRepository parts;
    private final PartMatcher matcher;

    DeliveryNoteWriter(DeliveryNoteRepository notes, PartRepository parts, PartMatcher matcher) {
        this.notes = notes;
        this.parts = parts;
        this.matcher = matcher;
    }

    @Transactional
    public DeliveryNoteView saveDraft(ExtractedDeliveryNote extracted, String provider, String filename) {
        List<Part> catalogue = parts.findAll();
        DeliveryNote note = new DeliveryNote(extracted, provider, filename);
        for (ExtractedDeliveryNote.Line line : extracted.lines()) {
            note.addLine(line, matcher.match(line.supplierSku(), line.description(), catalogue));
        }
        return DeliveryNoteView.of(notes.save(note));
    }
}

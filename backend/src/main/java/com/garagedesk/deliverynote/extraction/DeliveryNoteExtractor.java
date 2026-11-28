package com.garagedesk.deliverynote.extraction;

/**
 * Port for reading delivery notes. Two adapters exist: a deterministic rule-based parser that needs
 * no API key (used in tests, CI and demos), and a Claude-backed one that also reads photos and PDFs.
 */
public interface DeliveryNoteExtractor {

    /** Stable identifier stored with each draft, e.g. {@code rule-based} or {@code claude:<model>}. */
    String name();

    boolean supports(DeliveryNoteSource source);

    ExtractedDeliveryNote extract(DeliveryNoteSource source);
}

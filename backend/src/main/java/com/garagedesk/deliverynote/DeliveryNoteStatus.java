package com.garagedesk.deliverynote;

public enum DeliveryNoteStatus {
    /** Extracted and matched, waiting for review. Nothing has touched stock yet. */
    DRAFT,
    /** Reviewed and booked into stock. Immutable. */
    CONFIRMED
}

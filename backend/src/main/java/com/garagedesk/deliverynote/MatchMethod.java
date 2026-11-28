package com.garagedesk.deliverynote;

public enum MatchMethod {
    /** The supplier reference equals a catalogue SKU. */
    SKU,
    /** Fuzzy description match - needs a human glance. */
    NAME,
    /** Chosen by the reviewer. */
    MANUAL,
    /** No match: a new catalogue part is created on confirmation. */
    NONE
}

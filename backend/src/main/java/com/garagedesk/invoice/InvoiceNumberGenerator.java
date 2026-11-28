package com.garagedesk.invoice;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gapless, per-year invoice numbering. Spanish invoicing rules require correlative numbers, so a
 * database sequence (which leaks values on rollback) is not good enough. Instead the counter row is
 * updated inside the caller's transaction: the row lock serializes concurrent issuers, and a rollback
 * also rolls the counter back, so no number is ever skipped.
 */
@Component
public class InvoiceNumberGenerator {

    private final JdbcTemplate jdbc;

    public InvoiceNumberGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public InvoiceNumber next(int year) {
        Integer value = jdbc.queryForObject("""
                INSERT INTO invoice_sequence (year, last_value) VALUES (?, 1)
                ON CONFLICT (year) DO UPDATE SET last_value = invoice_sequence.last_value + 1
                RETURNING last_value
                """, Integer.class, year);
        if (value == null) {
            throw new IllegalStateException("invoice_sequence upsert returned no row");
        }
        return new InvoiceNumber(year, value);
    }
}

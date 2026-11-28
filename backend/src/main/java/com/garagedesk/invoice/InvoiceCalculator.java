package com.garagedesk.invoice;

import com.garagedesk.common.Money;
import java.math.BigDecimal;
import java.util.List;

/**
 * Invoice arithmetic. Each line is rounded to cents first and VAT is applied once on the subtotal,
 * which is how Spanish invoices are usually presented (base imponible + cuota de IVA).
 */
public final class InvoiceCalculator {

    private InvoiceCalculator() {
    }

    public static Totals compute(List<? extends Priced> lines, BigDecimal vatRate) {
        if (vatRate.signum() < 0 || vatRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("VAT rate must be in [0, 1): " + vatRate);
        }
        BigDecimal subtotal = lines.stream()
                .map(l -> Money.times(l.unitPrice(), l.quantity()))
                .reduce(Money.ZERO, BigDecimal::add);
        BigDecimal vat = Money.of(subtotal.multiply(vatRate));
        return new Totals(subtotal, vat, subtotal.add(vat));
    }

    public interface Priced {
        BigDecimal quantity();

        BigDecimal unitPrice();
    }

    public record Totals(BigDecimal subtotal, BigDecimal vatAmount, BigDecimal total) {
    }
}

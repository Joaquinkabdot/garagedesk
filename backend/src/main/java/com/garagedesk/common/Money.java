package com.garagedesk.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money helpers. All amounts are EUR with two decimals, rounded half-up as Spanish invoices expect. */
public final class Money {

    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private Money() {
    }

    public static BigDecimal of(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal times(BigDecimal unitPrice, BigDecimal quantity) {
        return of(unitPrice.multiply(quantity));
    }
}

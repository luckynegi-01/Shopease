package com.example.shop.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Paisa hamesha long (paise) mein store hota hai, API rupees (BigDecimal) mein baat karti hai. */
public final class Money {
    private Money() {}

    public static long toPaise(BigDecimal rupees) {
        return rupees.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public static BigDecimal toRupees(long paise) {
        return BigDecimal.valueOf(paise, 2);
    }
}

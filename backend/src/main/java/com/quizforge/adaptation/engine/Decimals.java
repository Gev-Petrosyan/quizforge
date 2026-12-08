package com.quizforge.adaptation.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fixed-point arithmetic for the adaptation engine. Scores are kept at six decimal places with banker's
 * rounding, which makes every calculation reproducible across machines; rounding for display happens
 * only in the presentation layer.
 */
public final class Decimals {

    public static final int SCALE = 6;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    private Decimals() {
    }

    public static BigDecimal ratio(long numerator, long denominator) {
        return BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), SCALE, ROUNDING);
    }

    public static BigDecimal weightedSum(BigDecimal weightA, BigDecimal valueA, BigDecimal weightB,
            BigDecimal valueB) {
        return weightA.multiply(valueA).add(weightB.multiply(valueB)).setScale(SCALE, ROUNDING);
    }

    public static BigDecimal product(BigDecimal a, BigDecimal b) {
        return a.multiply(b).setScale(SCALE, ROUNDING);
    }

    public static BigDecimal clampToUnitInterval(BigDecimal value) {
        if (value.signum() < 0) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        return value.compareTo(BigDecimal.ONE) > 0 ? BigDecimal.ONE.setScale(SCALE, ROUNDING) : value;
    }

    /** Human-readable form used in explanations: three decimals, but never fewer than two (0.50, 0.565). */
    public static String format(BigDecimal value) {
        BigDecimal rounded = value.setScale(3, ROUNDING).stripTrailingZeros();
        return (rounded.scale() < 2 ? rounded.setScale(2, ROUNDING) : rounded).toPlainString();
    }
}

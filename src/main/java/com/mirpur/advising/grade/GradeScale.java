package com.mirpur.advising.grade;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class GradeScale {
    public record Band(int threshold, String letter, BigDecimal point) {
        private Band(int threshold, String letter, String point) {
            this(threshold, letter, new BigDecimal(point));
        }
    }

    private static final List<Band> BANDS = List.of(
            new Band(80, "A+", "4.00"), new Band(75, "A", "3.75"),
            new Band(70, "A-", "3.50"), new Band(65, "B+", "3.25"),
            new Band(60, "B", "3.00"), new Band(55, "B-", "2.75"),
            new Band(50, "C+", "2.50"), new Band(45, "C", "2.25"),
            new Band(40, "D", "2.00"), new Band(0, "F", "0.00"));
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_MARK = BigDecimal.valueOf(10_000);

    public BigDecimal percentage(BigDecimal obtained, BigDecimal total) {
        return obtained.multiply(HUNDRED).divide(total, 4, RoundingMode.HALF_UP);
    }

    public Band band(BigDecimal obtained, BigDecimal total) {
        BigDecimal scaled = obtained.multiply(HUNDRED);
        return BANDS.stream()
                .filter(band -> scaled.compareTo(total.multiply(BigDecimal.valueOf(band.threshold()))) >= 0)
                .findFirst().orElseThrow();
    }

    public boolean validMark(BigDecimal value) {
        return value != null && value.signum() >= 0 && value.compareTo(MAX_MARK) <= 0
                && value.stripTrailingZeros().scale() <= 2;
    }
}

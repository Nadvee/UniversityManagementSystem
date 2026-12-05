package com.mirpur.advising.grade;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;

public final class CgpaCalculator {
    public record Attempt(long course, BigDecimal credit, BigDecimal point) {}
    public record Summary(BigDecimal cgpa, BigDecimal completedCredits) {}

    public Summary latestAttempts(List<Attempt> newestFirst) {
        var latest = new LinkedHashMap<Long, Attempt>();
        for (var attempt : newestFirst) latest.putIfAbsent(attempt.course(), attempt);
        var attempts = List.copyOf(latest.values());
        var completed = attempts.stream().filter(a -> a.point().compareTo(BigDecimal.valueOf(2)) >= 0)
                .map(Attempt::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Summary(average(attempts), completed);
    }

    public BigDecimal average(List<Attempt> attempts) {
        var credits = attempts.stream().map(Attempt::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (credits.signum() == 0) return null;
        var points = attempts.stream().map(a -> a.credit().multiply(a.point())).reduce(BigDecimal.ZERO, BigDecimal::add);
        return points.divide(credits, 2, RoundingMode.HALF_UP);
    }
}

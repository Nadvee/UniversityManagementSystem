package com.mirpur.advising.grade;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Blank marks are incomplete. A recorded zero is a valid score. */
public final class AssessmentBook {
    public record Assessment(String code, String name) {}
    public record Score(String assessment, long student, BigDecimal obtained) {}

    private final Map<String, BigDecimal> totals;
    private final List<Score> scores;

    public AssessmentBook(Map<String, BigDecimal> totals, List<Score> scores) {
        this.totals = Map.copyOf(totals);
        this.scores = List.copyOf(scores);
    }

    public boolean complete(long student, List<Assessment> assessments) {
        return assessments.stream().allMatch(assessment -> {
            var total = totals.get(assessment.code());
            return total != null && scores.stream().anyMatch(score -> score.student() == student
                    && score.assessment().equals(assessment.code()) && score.obtained().compareTo(total) <= 0);
        });
    }

    public BigDecimal totalMarks() {
        return totals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal obtainedMarks(long student) {
        return scores.stream().filter(score -> score.student() == student)
                .map(Score::obtained).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

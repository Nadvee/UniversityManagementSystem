package com.mirpur.advising.grade;

import java.math.BigDecimal;
import java.util.ArrayList;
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

    public List<String> missing(int students, List<Assessment> assessments) {
        if (students == 0) return List.of("This section has no confirmed students.");
        var missing = new ArrayList<String>();
        for (var assessment : assessments) {
            var total = totals.get(assessment.code());
            if (total == null) {
                missing.add(assessment.name() + ": total marks and student marks are missing.");
                continue;
            }
            long entered = scores.stream()
                    .filter(score -> score.assessment().equals(assessment.code()) && score.obtained().compareTo(total) <= 0)
                    .count();
            if (entered < students) {
                missing.add(assessment.name() + ": marks missing for " + (students - entered) + " student(s).");
            }
        }
        return missing;
    }

    public BigDecimal totalMarks() {
        return totals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal obtainedMarks(long student) {
        return scores.stream().filter(score -> score.student() == student)
                .map(Score::obtained).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

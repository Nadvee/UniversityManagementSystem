package com.mirpur.advising.grade;

import com.mirpur.advising.grade.AssessmentBook.Assessment;
import com.mirpur.advising.grade.CgpaCalculator.Attempt;
import com.mirpur.advising.shared.security.Access;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.number;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;
import static com.mirpur.advising.shared.db.JdbcDatabase.str;

@Service
public class GradeReportService {
    public record Report(List<Assessment> assessmentOptions, List<Map<String, Object>> results,
                         BigDecimal cgpa, BigDecimal sgpa) {}

    private final GradeReportRepository reports;
    private final Access access;
    private final CgpaCalculator cgpa = new CgpaCalculator();
    private final GradeScale scale = new GradeScale();

    public GradeReportService(GradeReportRepository reports, Access access) {
        this.reports = reports;
        this.access = access;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Report studentReport(Long semester) {
        return report(access.id(), semester, false);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Report adminReport(long student) {
        return report(student, null, true);
    }

    private Report report(long student, Long semester, boolean includeReopened) {
        var current = reports.currentMarks(student).stream().collect(Collectors.groupingBy(row -> number(row, "section_id")));
        var published = reports.publishedMarks(student).stream().collect(Collectors.groupingBy(row -> number(row, "section_id")));
        var rows = reports.courses(student, includeReopened).stream()
                .filter(row -> semester == null || number(row, "semester_id") == semester).toList();
        for (var row : rows) {
            long section = number(row, "section_id");
            boolean inProgress = "IN_PROGRESS".equals(row.get("status"));
            var marks = (inProgress ? current : published).getOrDefault(section, List.of());
            row.put("assessments", marks);
            if (!marks.isEmpty()) {
                var total = sum(marks, "total_marks");
                var obtained = sum(marks, "obtained_marks");
                row.put("total_marks", total);
                row.put("obtained_marks", obtained);
                if (!inProgress && marks.size() == GradebookService.ASSESSMENTS.size()) {
                    row.put("percentage", scale.percentage(obtained, total));
                }
            }
        }
        var displayed = rows.stream().filter(row -> "PUBLISHED".equals(row.get("status"))).map(this::attempt).toList();
        return new Report(GradebookService.ASSESSMENTS, rows, reports.cgpa(student), cgpa.average(displayed));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, String> reopen(long result) {
        long student = reports.resultStudent(result);
        reports.lockStudent(student);
        require(reports.reopen(result), "Only a published grade can be reopened.");
        updateStanding(student, reports.probationThreshold());
        reports.audit(access.id(), "REOPEN_GRADE", "result", result, "Grade reopened for correction.");
        return Map.of("message", "Grade reopened for correction.");
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockStudents(List<Long> students) {
        students.forEach(reports::lockStudent);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void updatePublishedGrades(long section, long teacher, List<Long> students, AssessmentBook book) {
        var course = reports.course(section);
        var threshold = reports.probationThreshold();
        for (long student : students) {
            if (book.complete(student, GradebookService.ASSESSMENTS)) {
                var band = scale.band(book.obtainedMarks(student), book.totalMarks());
                reports.publish(student, section, teacher, course, band);
                updateStanding(student, threshold);
            } else if (reports.withdrawIncomplete(student, section)) {
                updateStanding(student, threshold);
            }
        }
    }

    private void updateStanding(long student, BigDecimal threshold) {
        var summary = cgpa.latestAttempts(reports.publishedAttempts(student).stream().map(this::attempt).toList());
        var value = summary.cgpa();
        String standing = value == null ? "NEW" : value.compareTo(threshold) < 0 ? "PROBATION" : "NORMAL";
        reports.updateStanding(student, value, summary.completedCredits(), standing);
    }

    private Attempt attempt(Map<String, Object> row) {
        return new Attempt(number(row, "course_id"), (BigDecimal) row.get("credit"), (BigDecimal) row.get("grade_point"));
    }

    private BigDecimal sum(List<Map<String, Object>> marks, String field) {
        return marks.stream().map(mark -> (BigDecimal) mark.get(field)).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

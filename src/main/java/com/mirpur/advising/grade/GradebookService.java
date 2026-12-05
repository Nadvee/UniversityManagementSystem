package com.mirpur.advising.grade;

import com.mirpur.advising.grade.AssessmentBook.Assessment;
import com.mirpur.advising.grade.AssessmentBook.Score;
import com.mirpur.advising.shared.security.Access;
import com.mirpur.advising.teacher.TeacherRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.number;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;
import static com.mirpur.advising.shared.db.JdbcDatabase.str;

@Service
public class GradebookService {
    private static final List<Assessment> ASSESSMENTS = List.of(
            new Assessment("QUIZ_1", "Quiz 1"), new Assessment("QUIZ_2", "Quiz 2"),
            new Assessment("MID_TERM", "Midterm"), new Assessment("FINAL", "Final"),
            new Assessment("ASSIGNMENT", "Assignment"));

    public record Mark(Long studentId, BigDecimal obtainedMarks) {}
    public record MarksSubmission(long sectionId, String assessment, BigDecimal totalMarks, List<Mark> marks, Long revision) {}
    public record Calculation(long sectionId, Long revision) {}
    public record Result(String loginId, String fullName, BigDecimal totalMarks, BigDecimal obtainedMarks,
                         BigDecimal percentage, String grade, BigDecimal gradePoint) {}
    public record Gradebook(List<Assessment> assessmentOptions, List<Map<String, Object>> students,
                            List<Map<String, Object>> assessments, List<Map<String, Object>> marks, long revision,
                            List<String> missing, boolean calculated, List<Result> results) {}

    private final GradeScale scale = new GradeScale();
    private final GradebookRepository grades;
    private final TeacherRepository teachers;
    private final Access access;

    public GradebookService(GradebookRepository grades, TeacherRepository teachers, Access access) {
        this.grades = grades;
        this.teachers = teachers;
        this.access = access;
    }

    @Transactional
    public Gradebook view(long section) {
        teachers.lockAssignedSection(section, access.id());
        return gradebook(section);
    }

    @Transactional
    public Gradebook save(MarksSubmission submission) {
        long section = submission.sectionId();
        teachers.lockAssignedSection(section, access.id());
        checkRevision(number(grades.revision(section), "revision"), submission.revision());
        require(ASSESSMENTS.stream().anyMatch(a -> a.code().equals(submission.assessment())), "Choose a valid assessment.");
        var total = submission.totalMarks();
        require(scale.validMark(total) && total.signum() > 0,
                "Total marks must be greater than zero, at most 10,000, with up to two decimal places.");
        var students = teachers.studentsEnrollmentsList(section).stream()
                .map(row -> number(row, "student_id")).collect(Collectors.toSet());
        require(!students.isEmpty(), "This section has no confirmed students.");
        require(submission.marks() != null, "Enter the section's marks.");
        var submitted = new HashSet<Long>();
        for (var mark : submission.marks()) {
            require(mark != null && mark.studentId() != null && submitted.add(mark.studentId()),
                    "Each student must appear exactly once.");
            var obtained = mark.obtainedMarks();
            require(obtained == null || (scale.validMark(obtained) && obtained.compareTo(total) <= 0),
                    "Obtained marks must be between zero and the total, with up to two decimal places.");
        }
        require(students.equals(submitted), "The student list has changed. Reload the section before saving.");

        grades.saveTotal(section, submission.assessment(), total);
        for (var mark : submission.marks()) {
            grades.saveMark(section, submission.assessment(), mark.studentId(), mark.obtainedMarks());
        }
        grades.advanceRevision(section);
        return gradebook(section);
    }

    @Transactional
    public Gradebook calculate(Calculation calculation) {
        long section = calculation.sectionId();
        teachers.lockAssignedSection(section, access.id());
        var book = gradebook(section);
        checkRevision(book.revision(), calculation.revision());
        require(book.missing().isEmpty(), "Complete every assessment before calculating grades.");
        grades.markCalculated(section);
        return gradebook(section);
    }

    private Gradebook gradebook(long section) {
        var revision = grades.revision(section);
        long current = number(revision, "revision");
        var students = teachers.studentsEnrollmentsList(section);
        var totals = grades.totals(section);
        var marks = grades.marks(section);
        var totalByAssessment = new HashMap<String, BigDecimal>();
        for (var row : totals) totalByAssessment.put(str(row, "assessment"), (BigDecimal) row.get("total_marks"));
        var scores = marks.stream().map(row -> new Score(str(row, "assessment"), number(row, "student_id"),
                (BigDecimal) row.get("obtained_marks"))).toList();
        var assessments = new AssessmentBook(totalByAssessment, scores);
        var missing = assessments.missing(students.size(), ASSESSMENTS);
        boolean calculated = missing.isEmpty() && revision.get("calculated_revision") != null
                && number(revision, "calculated_revision") == current;
        var results = calculated ? calculateResults(students, assessments) : List.<Result>of();
        return new Gradebook(ASSESSMENTS, students, totals, marks, current, missing, calculated, results);
    }

    private List<Result> calculateResults(List<Map<String, Object>> students, AssessmentBook book) {
        var total = book.totalMarks();
        return students.stream().map(student -> {
            var obtained = book.obtainedMarks(number(student, "student_id"));
            var band = scale.band(obtained, total);
            return new Result(str(student, "login_id"), str(student, "full_name"), total, obtained,
                    scale.percentage(obtained, total), band.letter(), band.point());
        }).toList();
    }

    private void checkRevision(long revision, Long expected) {
        require(expected != null && expected == revision, "Marks changed. Reload the section before continuing.");
    }
}

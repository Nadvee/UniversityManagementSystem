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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.number;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;
import static com.mirpur.advising.shared.db.JdbcDatabase.str;
import static com.mirpur.advising.shared.security.FeaturePermission.GRADE_ENTRY;

@Service
public class GradebookService {
    static final List<Assessment> ASSESSMENTS = List.of(
            new Assessment("QUIZ_1", "Quiz 1"), new Assessment("QUIZ_2", "Quiz 2"),
            new Assessment("MID_TERM", "Midterm"), new Assessment("FINAL", "Final"),
            new Assessment("ASSIGNMENT", "Assignment"));

    public record Mark(Long studentId, BigDecimal obtainedMarks) {}
    public record MarksSubmission(long sectionId, String assessment, BigDecimal totalMarks, List<Mark> marks, Long revision) {}
    public record Gradebook(List<Assessment> assessmentOptions, List<Map<String, Object>> students,
                            List<Map<String, Object>> assessments, List<Map<String, Object>> marks, long revision) {}

    private final GradeScale scale = new GradeScale();
    private final GradebookRepository grades;
    private final TeacherRepository teachers;
    private final Access access;
    private final GradeReportService reports;

    public GradebookService(GradebookRepository grades, TeacherRepository teachers, Access access, GradeReportService reports) {
        this.grades = grades;
        this.teachers = teachers;
        this.access = access;
        this.reports = reports;
    }

    @Transactional
    public Gradebook view(long section) {
        access.requirePermission(GRADE_ENTRY);
        teachers.lockAssignedSection(section, access.id());
        return gradebook(section);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Gradebook save(MarksSubmission submission) {
        access.requirePermission(GRADE_ENTRY);
        long section = submission.sectionId();
        long teacher = access.id();
        teachers.requireAssignedSection(section, teacher);
        var students = studentIds(section);
        require(!students.isEmpty(), "This section has no confirmed students.");
        // Keep the student-then-section lock order used by enrollment and account deletion.
        reports.lockStudents(students);
        teachers.lockAssignedSection(section, teacher);
        require(students.equals(studentIds(section)), "The student list has changed. Reload the section before saving.");
        checkRevision(grades.revision(section), submission.revision());
        require(ASSESSMENTS.stream().anyMatch(a -> a.code().equals(submission.assessment())), "Choose a valid assessment.");
        var total = submission.totalMarks();
        require(scale.validMark(total) && total.signum() > 0,
                "Total marks must be greater than zero, at most 10,000, with up to two decimal places.");
        require(submission.marks() != null, "Enter the section's marks.");
        var submitted = new HashSet<Long>();
        for (var mark : submission.marks()) {
            require(mark != null && mark.studentId() != null && submitted.add(mark.studentId()),
                    "Each student must appear exactly once.");
            var obtained = mark.obtainedMarks();
            require(obtained == null || (scale.validMark(obtained) && obtained.compareTo(total) <= 0),
                    "Obtained marks must be between zero and the total, with up to two decimal places.");
        }
        require(new HashSet<>(students).equals(submitted), "The student list has changed. Reload the section before saving.");

        grades.saveTotal(section, submission.assessment(), total);
        for (var mark : submission.marks()) {
            grades.saveMark(section, submission.assessment(), mark.studentId(), mark.obtainedMarks());
        }
        grades.advanceRevision(section);
        var updated = gradebook(section);
        reports.updatePublishedGrades(section, teacher, students, assessmentBook(updated));
        return updated;
    }

    private List<Long> studentIds(long section) {
        return teachers.studentsEnrollmentsList(section).stream().map(row -> number(row, "student_id")).sorted().toList();
    }

    private Gradebook gradebook(long section) {
        return new Gradebook(ASSESSMENTS, teachers.studentsEnrollmentsList(section),
                grades.totals(section), grades.marks(section), grades.revision(section));
    }

    private AssessmentBook assessmentBook(Gradebook book) {
        var totalByAssessment = new HashMap<String, BigDecimal>();
        for (var row : book.assessments()) totalByAssessment.put(str(row, "assessment"), (BigDecimal) row.get("total_marks"));
        var scores = book.marks().stream().map(row -> new Score(str(row, "assessment"), number(row, "student_id"),
                (BigDecimal) row.get("obtained_marks"))).toList();
        return new AssessmentBook(totalByAssessment, scores);
    }

    private void checkRevision(long revision, Long expected) {
        require(expected != null && expected == revision, "Marks changed. Reload the section before continuing.");
    }
}

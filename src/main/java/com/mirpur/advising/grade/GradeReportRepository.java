package com.mirpur.advising.grade;

import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class GradeReportRepository extends BaseRepository {
    public GradeReportRepository(JdbcDatabase database) {
        super(database);
    }

    public void lockStudent(long student) {
        database.one("SELECT user_id FROM students WHERE user_id=? FOR UPDATE", student);
    }

    public Map<String, Object> course(long section) {
        return database.one("""
                SELECT s.course_id,s.semester_id,c.credit FROM sections s JOIN courses c ON c.id=s.course_id WHERE s.id=?
                """, section);
    }

    public void publish(long student, long section, long teacher, Map<String, Object> course, GradeScale.Band band) {
        database.exec("""
                INSERT INTO results(student_id,course_id,section_id,semester_id,grade,grade_point,credit,status,entered_by)
                VALUES(?,?,?,?,?,?,?,'PUBLISHED',?)
                ON DUPLICATE KEY UPDATE grade=?,grade_point=?,credit=?,status='PUBLISHED',
                        entered_by=?,entered_at=CURRENT_TIMESTAMP
                """, student, course.get("course_id"), section, course.get("semester_id"), band.letter(), band.point(),
                course.get("credit"), teacher, band.letter(), band.point(), course.get("credit"), teacher);
        long result = database.count("SELECT id FROM results WHERE student_id=? AND section_id=?", student, section);
        database.exec("DELETE FROM published_assessment_marks WHERE result_id=?", result);
        database.exec("""
                INSERT INTO published_assessment_marks(result_id,assessment,total_marks,obtained_marks)
                SELECT ?,m.assessment,a.total_marks,m.obtained_marks FROM assessment_marks m
                JOIN section_assessments a ON a.section_id=m.section_id AND a.assessment=m.assessment
                WHERE m.student_id=? AND m.section_id=?
                """, result, student, section);
    }

    public boolean withdrawIncomplete(long student, long section) {
        return database.exec("""
                UPDATE results SET status='IN_PROGRESS'
                WHERE student_id=? AND section_id=? AND status IN ('DRAFT','PUBLISHED')
                """, student, section) > 0;
    }

    public long resultStudent(long result) {
        return JdbcDatabase.number(database.one("SELECT student_id FROM results WHERE id=?", result), "student_id");
    }

    public boolean reopen(long result) {
        return database.exec("UPDATE results SET status='DRAFT' WHERE id=? AND status='PUBLISHED'", result) == 1;
    }

    public List<Map<String, Object>> courses(long student, boolean includeReopened) {
        return database.list("""
                SELECT r.id,s.id AS section_id,s.semester_id,s.course_id,t.name AS semester,c.code,c.name,
                       COALESCE(r.credit,c.credit) AS credit,COALESCE(r.status,'IN_PROGRESS') AS status,
                       CASE WHEN r.status IN ('PUBLISHED','DRAFT') THEN r.grade END AS grade,
                       CASE WHEN r.status IN ('PUBLISHED','DRAFT') THEN r.grade_point END AS grade_point
                FROM sections s JOIN courses c ON c.id=s.course_id JOIN semesters t ON t.id=s.semester_id
                LEFT JOIN results r ON r.section_id=s.id AND r.student_id=?
                WHERE (r.status IN ('PUBLISHED','DRAFT') OR EXISTS (
                    SELECT 1 FROM assessment_marks m JOIN enrollments e
                    ON e.section_id=m.section_id AND e.student_id=m.student_id
                    WHERE m.section_id=s.id AND m.student_id=? AND e.status='CONFIRMED'
                )) AND (?=TRUE OR r.status IS NULL OR r.status<>'DRAFT')
                ORDER BY t.start_date DESC,t.id DESC,r.entered_at DESC,r.id DESC,c.code,s.id
                """, student, student, includeReopened);
    }

    public List<Map<String, Object>> currentMarks(long student) {
        return database.list("""
                SELECT m.section_id,m.assessment,a.total_marks,m.obtained_marks FROM assessment_marks m
                JOIN section_assessments a ON a.section_id=m.section_id AND a.assessment=m.assessment
                JOIN enrollments e ON e.section_id=m.section_id AND e.student_id=m.student_id
                WHERE m.student_id=? AND e.status='CONFIRMED'
                """, student);
    }

    public List<Map<String, Object>> publishedMarks(long student) {
        return database.list("""
                SELECT r.section_id,m.assessment,m.total_marks,m.obtained_marks FROM published_assessment_marks m
                JOIN results r ON r.id=m.result_id WHERE r.student_id=? AND r.status IN ('PUBLISHED','DRAFT')
                """, student);
    }

    public BigDecimal cgpa(long student) {
        return (BigDecimal) database.one("SELECT cgpa FROM students WHERE user_id=?", student).get("cgpa");
    }

    public List<Map<String, Object>> publishedAttempts(long student) {
        return database.list("""
                SELECT r.course_id,r.grade_point,r.credit FROM results r JOIN semesters t ON t.id=r.semester_id
                WHERE r.student_id=? AND r.status='PUBLISHED'
                ORDER BY t.start_date DESC,t.id DESC,r.entered_at DESC,r.id DESC
                """, student);
    }

    public BigDecimal probationThreshold() {
        return database.jdbc().queryForObject(
                "SELECT COALESCE(MAX(probation_cgpa_threshold),2.00) FROM advising_rules WHERE semester_id=?",
                BigDecimal.class, semester());
    }

    public void updateStanding(long student, BigDecimal cgpa, BigDecimal completed, String status) {
        database.exec("UPDATE students SET cgpa=?,total_credits_completed=?,status=? WHERE user_id=?",
                cgpa, completed, status, student);
    }
}

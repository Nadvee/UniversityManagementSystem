package com.mirpur.advising.grade;

import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class GradebookRepository extends BaseRepository {
    public GradebookRepository(JdbcDatabase database) {
        super(database);
    }

    public Map<String, Object> revision(long section) {
        return database.one("""
                SELECT COALESCE(g.revision, 0) AS revision, g.calculated_revision
                FROM sections s LEFT JOIN gradebooks g ON g.section_id=s.id WHERE s.id=?
                """, section);
    }

    public List<Map<String, Object>> totals(long section) {
        return database.list("SELECT assessment,total_marks FROM section_assessments WHERE section_id=?", section);
    }

    public List<Map<String, Object>> marks(long section) {
        return database.list("""
                SELECT m.assessment,m.student_id,m.obtained_marks
                FROM assessment_marks m JOIN enrollments e ON e.section_id=m.section_id AND e.student_id=m.student_id
                WHERE m.section_id=? AND e.status='CONFIRMED'
                """, section);
    }

    public void saveTotal(long section, String assessment, BigDecimal total) {
        database.exec("""
                INSERT INTO section_assessments(section_id,assessment,total_marks) VALUES(?,?,?)
                ON DUPLICATE KEY UPDATE total_marks=?
                """, section, assessment, total, total);
    }

    public void saveMark(long section, String assessment, long student, BigDecimal mark) {
        if (mark == null) {
            database.exec("DELETE FROM assessment_marks WHERE section_id=? AND assessment=? AND student_id=?",
                    section, assessment, student);
            return;
        }
        database.exec("""
                INSERT INTO assessment_marks(section_id,assessment,student_id,obtained_marks) VALUES(?,?,?,?)
                ON DUPLICATE KEY UPDATE obtained_marks=?
                """, section, assessment, student, mark, mark);
    }

    public void advanceRevision(long section) {
        database.exec("""
                INSERT INTO gradebooks(section_id,revision) VALUES(?,1)
                ON DUPLICATE KEY UPDATE revision=revision+1,calculated_revision=NULL
                """, section);
    }

    public void markCalculated(long section) {
        database.exec("UPDATE gradebooks SET calculated_revision=revision WHERE section_id=?", section);
    }
}

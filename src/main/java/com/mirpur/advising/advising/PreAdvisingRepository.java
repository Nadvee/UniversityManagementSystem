package com.mirpur.advising.advising;

import com.mirpur.advising.catalog.CatalogSql;
import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class PreAdvisingRepository extends BaseRepository {
    public PreAdvisingRepository(JdbcDatabase database) {
        super(database);
    }

    public List<Map<String, Object>> offered(long semester) {
        return database.list(CatalogSql.SELECT +
                " WHERE s.semester_id=? AND s.is_offered=TRUE ORDER BY c.code,s.section_no", semester);
    }

    public List<Map<String, Object>> saved(long student, long semester) {
        return database.list(CatalogSql.SELECT + """
                JOIN pre_advising_list p ON p.section_id=s.id
                WHERE p.student_id=? AND p.semester_id=? AND s.semester_id=p.semester_id
                ORDER BY c.code,s.section_no
                """, student, semester);
    }

    public void lockStudent(long student) {
        database.one("SELECT user_id FROM students WHERE user_id=? FOR UPDATE", student);
    }

    public boolean lockOfferedSection(long section, long semester) {
        return !database.list("""
                SELECT s.id FROM sections s WHERE s.id=? AND s.semester_id=? AND s.is_offered=TRUE
                  AND NOT EXISTS (SELECT 1 FROM deleted_offerings x WHERE x.section_id=s.id)
                FOR UPDATE
                """, section, semester).isEmpty();
    }

    public void add(long student, long section, long semester) {
        database.exec("""
                INSERT INTO pre_advising_list(student_id,section_id,semester_id) VALUES(?,?,?)
                ON DUPLICATE KEY UPDATE section_id=?
                """, student, section, semester, section);
    }

    public void remove(long student, long section, long semester) {
        database.exec("DELETE FROM pre_advising_list WHERE student_id=? AND section_id=? AND semester_id=?",
                student, section, semester);
    }

    public boolean overlaps(long student, long section, long semester) {
        return database.count("""
                SELECT COUNT(*) FROM section_schedules a
                JOIN section_schedules b ON a.day=b.day AND a.start_time<b.end_time AND b.start_time<a.end_time
                JOIN pre_advising_list p ON p.section_id=b.section_id
                JOIN sections s ON s.id=p.section_id AND s.is_offered=TRUE
                WHERE a.section_id=? AND b.section_id<>a.section_id AND p.student_id=? AND p.semester_id=?
                """, section, student, semester) > 0;
    }
}

package com.mirpur.advising.account;

import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardTaskRepository extends BaseRepository {
    public DashboardTaskRepository(JdbcDatabase database) {
        super(database);
    }

    public List<Map<String, Object>> list(long owner) {
        return database.list("""
                SELECT id, title, due_date, completed FROM dashboard_tasks WHERE user_id=?
                ORDER BY completed, CASE WHEN due_date IS NULL THEN 1 ELSE 0 END, due_date, id
                """, owner);
    }

    public long create(long owner, String title, LocalDate dueDate) {
        return database.insert("INSERT INTO dashboard_tasks(user_id,title,due_date) VALUES(?,?,?)", owner, title, dueDate);
    }

    public void lock(long owner, long id) {
        database.one("SELECT id FROM dashboard_tasks WHERE user_id=? AND id=? FOR UPDATE", owner, id);
    }

    public void edit(long owner, long id, String title, LocalDate dueDate) {
        database.exec("UPDATE dashboard_tasks SET title=?,due_date=? WHERE user_id=? AND id=?", title, dueDate, owner, id);
    }

    public void complete(long owner, long id, boolean completed) {
        database.exec("UPDATE dashboard_tasks SET completed=? WHERE user_id=? AND id=?", completed, owner, id);
    }

    public void delete(long owner, long id) {
        database.exec("DELETE FROM dashboard_tasks WHERE user_id=? AND id=?", owner, id);
    }
}

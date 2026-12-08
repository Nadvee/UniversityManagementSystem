package com.mirpur.advising.account;

import com.mirpur.advising.shared.security.Access;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;

@Service
public class DashboardTaskService {
    public record Details(String title, LocalDate dueDate) {
        public Details {
            title = title == null ? "" : title.strip();
            require(!title.isEmpty() && title.length() <= 160, "Enter a task name of up to 160 characters.");
            require(dueDate == null || dueDate.getYear() >= 1000 && dueDate.getYear() <= 9999, "Enter a valid due date.");
        }
    }

    private final DashboardTaskRepository tasks;
    private final Access access;

    public DashboardTaskService(DashboardTaskRepository tasks, Access access) {
        this.tasks = tasks;
        this.access = access;
    }

    public List<Map<String, Object>> list() {
        return tasks.list(access.id());
    }

    public long create(Details details) {
        return tasks.create(access.id(), details.title(), details.dueDate());
    }

    @Transactional
    public void edit(long id, Details details) {
        long owner = access.id();
        tasks.lock(owner, id);
        tasks.edit(owner, id, details.title(), details.dueDate());
    }

    @Transactional
    public void complete(long id, Boolean completed) {
        require(completed != null, "Choose a completion status.");
        long owner = access.id();
        tasks.lock(owner, id);
        tasks.complete(owner, id, completed);
    }

    @Transactional
    public void delete(long id) {
        long owner = access.id();
        tasks.lock(owner, id);
        tasks.delete(owner, id);
    }
}

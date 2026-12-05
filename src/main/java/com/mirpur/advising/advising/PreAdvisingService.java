package com.mirpur.advising.advising;

import com.mirpur.advising.catalog.CourseFilter;
import com.mirpur.advising.seat.SeatService;
import com.mirpur.advising.shared.security.Access;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.number;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;

@Service
public class PreAdvisingService {
    private final PreAdvisingRepository db;
    private final AdvisingService advising;
    private final SeatService seats;
    private final Access access;

    public PreAdvisingService(PreAdvisingRepository db, AdvisingService advising, SeatService seats, Access access) {
        this.db = db;
        this.advising = advising;
        this.seats = seats;
        this.access = access;
    }

    public List<Map<String, Object>> offered(Map<String, String> filters) {
        var filter = new CourseFilter(filters);
        if (filter.isEmpty()) return List.of();
        return seats.merge(db.offered(db.semester()).stream().filter(filter::matches).toList());
    }

    public List<String> suggest(String type, String query) {
        var field = CourseFilter.Field.fromParameter(type);
        var filter = new CourseFilter(Map.of(type, query));
        return db.offered(db.semester()).stream().filter(filter::matches).map(field::display)
                .filter(value -> !value.isBlank()).distinct().sorted(String.CASE_INSENSITIVE_ORDER).limit(12).toList();
    }

    public List<Map<String, Object>> saved() {
        long student = access.id();
        long semester = db.semester();
        return db.saved(student, semester).stream().map(row -> {
            row.put("warnings", warnings(student, number(row, "id"), semester, Boolean.TRUE.equals(row.get("is_offered"))));
            return row;
        }).toList();
    }

    public List<Map<String, Object>> shortlist(long student) {
        return db.saved(student, db.semester());
    }

    @Transactional
    public Map<String, Object> add(long section) {
        long student = access.id();
        db.lockStudent(student);
        long semester = db.semester();
        require(db.lockOfferedSection(section, semester), "This section is not offered this semester.");
        db.add(student, section, semester);
        return Map.of("message", "Added to your pre-advising list.", "warnings", warnings(student, section, semester, true));
    }

    @Transactional
    public void remove(long section) {
        long student = access.id();
        db.lockStudent(student);
        db.remove(student, section, db.semester());
    }

    private List<String> warnings(long student, long section, long semester, boolean offered) {
        if (!offered) return List.of("This section is no longer offered.");
        var messages = new ArrayList<>(advising.warnings(student, section));
        if (db.overlaps(student, section, semester)) {
            messages.add("This section overlaps another course in your pre-advising list.");
        }
        return messages;
    }
}

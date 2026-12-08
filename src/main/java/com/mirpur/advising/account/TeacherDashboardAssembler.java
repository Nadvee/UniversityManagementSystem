package com.mirpur.advising.account;

import com.mirpur.advising.advising.StudentRepository;
import java.util.*;
import org.springframework.stereotype.Component;

@Component public final class TeacherDashboardAssembler implements DashboardAssembler {
    private final StudentRepository db;
    public TeacherDashboardAssembler(StudentRepository db) {
        this.db = db;
    }
    public String role() {
        return "TEACHER";
    }
    public Map<String, Object> assemble(Map<String, Object> user) {
        long teacherId = ((Number) user.get("id")).longValue();
        long semesterId = db.semester();
        var result = new LinkedHashMap < String, Object >();
        result.put("user", user);
        result.put("profile", db.dashboardTeachersRecord(teacherId));
        result.put("assigned", db.dashboardSectionsCount(teacherId, semesterId));
        result.put("pending", db.dashboardTeacherCourseChoicesCount(teacherId));
        result.put("routine", db.dashboardTeachingSchedule(teacherId, semesterId));
        return result;
    }
}

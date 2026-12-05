package com.mirpur.advising;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mirpur.advising.admin.AdminService;
import com.mirpur.advising.shared.db.JdbcDatabase;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:attendance;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=DAY;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=", "app.cache-enabled=false"
})
@AutoConfigureMockMvc(print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
class TeacherAttendanceTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcDatabase db;
    @Autowired AdminService admin;
    @Autowired Clock clock;

    @Test
    void assignedTeacherCanRecordAndCorrectAttendanceByDate() throws Exception {
        long teacher = account("TEACHER", "T951001");
        long otherTeacher = account("TEACHER", "T951002");
        long student = account("STUDENT", "S951001");
        long otherStudent = account("STUDENT", "S951002");
        long section = db.count("SELECT MIN(id) FROM sections WHERE semester_id=?", db.semester());
        db.exec("UPDATE sections SET teacher_id=? WHERE id=?", teacher, section);
        long enrollment = enroll(student, section);
        long otherEnrollment = enroll(otherStudent, section);
        db.exec("UPDATE enrollments SET status='DROPPED' WHERE id=?", otherEnrollment);

        String path = "/api/teacher/sections/" + section + "/attendance";
        LocalDate today = LocalDate.now(clock);
        var owner = actingAs(teacher, "TEACHER");
        var other = actingAs(otherTeacher, "TEACHER");
        read(path, today, owner).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].login_id").value("S951001"))
                .andExpect(jsonPath("$[0].enrollment_id").value(enrollment))
                .andExpect(jsonPath("$[0].attendance_status").isEmpty());
        read(path, today, other).andExpect(status().isNotFound());
        save(path, today, other, Map.of(enrollment, "PRESENT")).andExpect(status().isNotFound());
        read(path, today, actingAs(student, "STUDENT")).andExpect(status().isForbidden());
        save(path, today.plusDays(1), owner, Map.of(enrollment, "PRESENT")).andExpect(status().isBadRequest());
        save(path, today, owner, Map.of(enrollment, "PRESENT", otherEnrollment, "ABSENT"))
                .andExpect(status().isBadRequest());
        read(path, today, owner).andExpect(jsonPath("$[0].attendance_status").isEmpty());

        save(path, today, owner, Map.of(enrollment, "PRESENT")).andExpect(status().isOk());
        read(path, today, owner).andExpect(jsonPath("$[0].attendance_status").value("PRESENT"));
        read(path, today.minusDays(1), owner).andExpect(jsonPath("$[0].attendance_status").isEmpty());
        save(path, today, owner, Map.of(enrollment, "ABSENT")).andExpect(status().isOk());
        read(path, today, owner).andExpect(jsonPath("$[0].attendance_status").value("ABSENT"));

        db.exec("DELETE FROM enrollments WHERE id=?", enrollment);
        read(path, today, owner).andExpect(jsonPath("$.length()").value(0));
    }

    private long account(String role, String login) {
        long actor = db.count("SELECT id FROM users WHERE login_id='admin'");
        admin.account(actor, role, Map.of("loginId", login, "name", login, "departmentCode", "CSE", "subject", "CSE"));
        return db.count("SELECT id FROM users WHERE login_id=?", login);
    }

    private long enroll(long student, long section) {
        return db.insert("INSERT INTO enrollments(student_id,section_id,semester_id,status) VALUES(?,?,?,'CONFIRMED')",
                student, section, db.semester());
    }

    private RequestPostProcessor actingAs(long id, String role) {
        return authentication(new UsernamePasswordAuthenticationToken(id, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private ResultActions read(String path, LocalDate date, RequestPostProcessor actor)
            throws Exception {
        return mvc.perform(get(path).param("date", date.toString()).with(actor));
    }

    private ResultActions save(String path, LocalDate date, RequestPostProcessor actor,
            Map<Long, String> marks) throws Exception {
        return mvc.perform(put(path).param("date", date.toString()).with(actor)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("marks", marks))));
    }
}

package com.mirpur.advising;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mirpur.advising.admin.AccountDeletionService;
import com.mirpur.advising.admin.AdminService;
import com.mirpur.advising.shared.db.JdbcDatabase;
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
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:gradebook;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=DAY;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa", "spring.datasource.password=", "app.cache-enabled=false"
})
@AutoConfigureMockMvc(print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
class TeacherGradebookTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcDatabase db;
    @Autowired AdminService admin;
    @Autowired AccountDeletionService accountDeletion;

    private record Score(long studentId, String obtainedMarks) {}

    @Test
    void savesDraftsAndCalculatesOnlyForTheAssignedTeacher() throws Exception {
        long adminId = db.count("SELECT id FROM users WHERE login_id='admin'");
        long teacher = account(adminId, "TEACHER", "T952001");
        long otherTeacher = account(adminId, "TEACHER", "T952002");
        long first = account(adminId, "STUDENT", "S952001");
        long second = account(adminId, "STUDENT", "S952002");
        long section = db.count("SELECT MIN(id) FROM sections WHERE semester_id=?", db.semester());
        db.exec("UPDATE sections SET teacher_id=?,seats_taken=2 WHERE id=?", teacher, section);
        for (long student : List.of(first, second)) {
            db.exec("INSERT INTO enrollments(student_id,section_id,semester_id,status) VALUES(?,?,?,'CONFIRMED')",
                    student, section, db.semester());
        }

        String url = "/api/teacher/sections/" + section + "/gradebook";
        var owner = as(teacher, "TEACHER");
        var other = as(otherTeacher, "TEACHER");
        mvc.perform(get(url).with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.assessmentOptions.length()").value(5))
                .andExpect(jsonPath("$.revision").value(0));
        mvc.perform(get(url).with(other)).andExpect(status().isNotFound());
        mvc.perform(get(url).with(as(first, "STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(get(url).with(as(adminId, "ADMIN"))).andExpect(status().isForbidden());
        var draft = List.of(new Score(first, null), new Score(second, "0"));
        save(other, section, "QUIZ_1", draft, 0).andExpect(status().isNotFound());
        save(owner, section, "QUIZ_1", List.of(new Score(first, "20.01"), new Score(second, "0")), 0)
                .andExpect(status().isBadRequest());
        save(owner, section, "QUIZ_1", List.of(new Score(first, "0")), 0).andExpect(status().isBadRequest());
        save(owner, section, "QUIZ_1", draft, 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.marks.length()").value(1))
                .andExpect(jsonPath("$.marks[0].obtained_marks").value(0));
        calculate(owner, section, 1).andExpect(status().isBadRequest());
        save(owner, section, "QUIZ_1", draft, 0).andExpect(status().isBadRequest());

        int revision = 1;
        for (String assessment : List.of("QUIZ_1", "QUIZ_2", "MID_TERM", "FINAL", "ASSIGNMENT")) {
            var marks = List.of(new Score(first, assessment.equals("QUIZ_1") ? "15.99" : "16"), new Score(second, "0"));
            save(owner, section, assessment, marks, revision++).andExpect(status().isOk());
        }
        calculate(owner, section, revision).andExpect(status().isOk())
                .andExpect(jsonPath("$.calculated").value(true))
                .andExpect(jsonPath("$.results[0].percentage").value(79.99))
                .andExpect(jsonPath("$.results[0].grade").value("A"))
                .andExpect(jsonPath("$.results[0].gradePoint").value(3.75))
                .andExpect(jsonPath("$.results[1].grade").value("F"));
        mvc.perform(get(url).with(owner)).andExpect(jsonPath("$.calculated").value(true));
        save(owner, section, "QUIZ_1", draft, revision).andExpect(status().isOk())
                .andExpect(jsonPath("$.calculated").value(false))
                .andExpect(jsonPath("$.results").isEmpty());

        accountDeletion.delete(adminId, first, "STUDENT");
        assertThat(db.count("SELECT COUNT(*) FROM assessment_marks WHERE student_id=?", first)).isZero();
        mvc.perform(get(url).with(owner)).andExpect(jsonPath("$.students.length()").value(1));
    }

    private long account(long actor, String role, String login) {
        admin.account(actor, role, Map.of("loginId", login, "name", login, "departmentCode", "CSE", "subject", "CSE"));
        return db.count("SELECT id FROM users WHERE login_id=?", login);
    }

    private RequestPostProcessor as(long id, String role) {
        return authentication(new UsernamePasswordAuthenticationToken(id, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private ResultActions save(RequestPostProcessor teacher, long section, String assessment, List<Score> marks,
                               int revision) throws Exception {
        return submit("/api/teacher/grades/save", teacher, Map.of(
                "sectionId", section, "assessment", assessment, "totalMarks", "20", "marks", marks, "revision", revision));
    }

    private ResultActions calculate(RequestPostProcessor teacher, long section, int revision) throws Exception {
        return submit("/api/teacher/grades/calculate", teacher, Map.of("sectionId", section, "revision", revision));
    }

    private ResultActions submit(String path, RequestPostProcessor teacher, Map<String, Object> body) throws Exception {
        return mvc.perform(post(path).with(teacher).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }
}

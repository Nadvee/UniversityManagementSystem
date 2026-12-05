package com.mirpur.advising;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mirpur.advising.admin.AccountDeletionService;
import com.mirpur.advising.admin.AdminService;
import com.mirpur.advising.advising.AdvisingRepository;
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
    @Autowired AdvisingRepository advising;

    private record Score(long studentId, String obtainedMarks) {}

    @Test
    void publishesSavedMarksAndSupportsAdminCorrections() throws Exception {
        long adminId = db.count("SELECT id FROM users WHERE login_id='admin'");
        long teacher = account(adminId, "TEACHER", "T952001");
        long otherTeacher = account(adminId, "TEACHER", "T952002");
        long first = account(adminId, "STUDENT", "S952001");
        long second = account(adminId, "STUDENT", "S952002");
        long section = db.count("SELECT MIN(id) FROM sections WHERE semester_id=?", db.semester());
        long course = db.count("SELECT course_id FROM sections WHERE id=?", section);
        db.exec("UPDATE sections SET teacher_id=?,seats_taken=2 WHERE id=?", teacher, section);
        for (long student : List.of(first, second)) {
            db.exec("INSERT INTO enrollments(student_id,section_id,semester_id,status) VALUES(?,?,?,'CONFIRMED')",
                    student, section, db.semester());
        }

        String url = "/api/teacher/sections/" + section + "/gradebook";
        var owner = as(teacher, "TEACHER");
        var other = as(otherTeacher, "TEACHER");
        var firstStudent = as(first, "STUDENT");
        var secondStudent = as(second, "STUDENT");
        var administrator = as(adminId, "ADMIN");
        mvc.perform(get(url).with(owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.assessmentOptions.length()").value(5))
                .andExpect(jsonPath("$.revision").value(0));
        mvc.perform(get(url).with(other)).andExpect(status().isNotFound());
        mvc.perform(get(url).with(firstStudent)).andExpect(status().isForbidden());
        mvc.perform(get(url).with(administrator)).andExpect(status().isForbidden());
        mvc.perform(get("/api/grades").with(owner)).andExpect(status().isForbidden());
        var draft = List.of(new Score(first, null), new Score(second, "0"));
        save(other, section, "QUIZ_1", draft, 0).andExpect(status().isNotFound());
        save(owner, section, "QUIZ_1", List.of(new Score(first, "20.01"), new Score(second, "0")), 0)
                .andExpect(status().isBadRequest());
        save(owner, section, "QUIZ_1", List.of(new Score(first, "0")), 0).andExpect(status().isBadRequest());
        save(owner, section, "QUIZ_1", draft, 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.marks.length()").value(1))
                .andExpect(jsonPath("$.marks[0].obtained_marks").value(0));
        mvc.perform(get("/api/grades").with(firstStudent)).andExpect(status().isOk())
                .andExpect(jsonPath("$.results").isEmpty());
        mvc.perform(get("/api/grades").with(secondStudent)).andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.results[0].assessments[0].obtained_marks").value(0))
                .andExpect(jsonPath("$.results[0].grade").isEmpty());
        save(owner, section, "QUIZ_1", draft, 0).andExpect(status().isBadRequest());

        int revision = 1;
        for (String assessment : List.of("QUIZ_1", "QUIZ_2", "MID_TERM", "FINAL", "ASSIGNMENT")) {
            var marks = List.of(new Score(first, assessment.equals("QUIZ_1") ? "15.99" : "16"), new Score(second, "0"));
            save(owner, section, assessment, marks, revision++).andExpect(status().isOk());
        }
        mvc.perform(get("/api/grades").with(firstStudent).param("semesterId", String.valueOf(db.semester())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.results.length()").value(1))
                .andExpect(jsonPath("$.results[0].percentage").value(79.99))
                .andExpect(jsonPath("$.results[0].grade").value("A"))
                .andExpect(jsonPath("$.results[0].grade_point").value(3.75))
                .andExpect(jsonPath("$.results[0].assessments.length()").value(5))
                .andExpect(jsonPath("$.cgpa").value(3.75)).andExpect(jsonPath("$.sgpa").value(3.75));
        mvc.perform(get("/api/grades").with(secondStudent))
                .andExpect(jsonPath("$.results[0].grade").value("F"));
        assertThat(advising.warningsPrerequisiteRecords(first, course).get(0).get("passed")).isEqualTo(true);
        assertThat(advising.warningsPrerequisiteRecords(second, course).get(0).get("passed")).isEqualTo(false);
        mvc.perform(get("/api/grades").with(firstStudent).param("semesterId", "9999"))
                .andExpect(jsonPath("$.results").isEmpty());

        String adminDetail = "/api/admin/students/" + first;
        mvc.perform(get(adminDetail).with(administrator)).andExpect(status().isOk())
                .andExpect(jsonPath("$.gradeReport.results[0].grade").value("A"));
        long result = db.count("SELECT id FROM results WHERE student_id=? AND section_id=?", first, section);
        String reopen = "/api/admin/grades/" + result + "/reopen";
        mvc.perform(post(reopen).with(firstStudent)).andExpect(status().isForbidden());
        mvc.perform(post(reopen).with(administrator)).andExpect(status().isOk());
        mvc.perform(get(adminDetail).with(administrator))
                .andExpect(jsonPath("$.gradeReport.results[0].status").value("DRAFT"));
        mvc.perform(get("/api/grades").with(firstStudent)).andExpect(jsonPath("$.results").isEmpty())
                .andExpect(jsonPath("$.cgpa").isEmpty());
        assertThat(advising.warningsPrerequisiteRecords(first, course)).isEmpty();

        save(owner, section, "QUIZ_1", List.of(new Score(first, "16"), new Score(second, "0")), revision++)
                .andExpect(status().isOk());
        mvc.perform(get("/api/grades").with(firstStudent))
                .andExpect(jsonPath("$.results[0].grade").value("A+"))
                .andExpect(jsonPath("$.cgpa").value(4));
        save(owner, section, "QUIZ_1", draft, revision).andExpect(status().isOk());
        mvc.perform(get("/api/grades").with(firstStudent))
                .andExpect(jsonPath("$.results[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.results[0].assessments.length()").value(4))
                .andExpect(jsonPath("$.results[0].grade").isEmpty());

        accountDeletion.delete(adminId, first, "STUDENT");
        assertThat(db.count("SELECT COUNT(*) FROM assessment_marks WHERE student_id=?", first)).isZero();
        assertThat(db.count("SELECT COUNT(*) FROM published_assessment_marks WHERE result_id=?", result)).isZero();
        assertThat(db.count("SELECT COUNT(*) FROM results WHERE id=?", result)).isZero();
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

    private ResultActions submit(String path, RequestPostProcessor teacher, Map<String, Object> body) throws Exception {
        return mvc.perform(post(path).with(teacher).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }
}

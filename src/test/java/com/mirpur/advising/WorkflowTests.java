package com.mirpur.advising;
import com.fasterxml.jackson.databind.*;
import com.mirpur.advising.seed.SeedRunner;
import com.mirpur.advising.shared.db.JdbcDatabase;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:workflow_core;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=DAY;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","app.cache-enabled=false","app.admin-password=test-admin"})
@AutoConfigureMockMvc(print=org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class) @TestInstance(TestInstance.Lifecycle.PER_CLASS)
class WorkflowTests {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcDatabase db;
    @Autowired SeedRunner seed;
    String admin,teacher,student,other;long first,second,window;
    JsonNode call(String method,String path,String token,Object body,int expected) throws Exception {
        var request=switch(method){case "POST"->post(path);case "PUT"->put(path);case "PATCH"->patch(path);case "DELETE"->delete(path);default->get(path);};
        if(token!=null)request.header("Authorization","Bearer "+token);if(body!=null)request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        var response=mvc.perform(request).andReturn().getResponse();assertThat(response.getStatus()).as(method+" "+path+" "+response.getContentAsString()).isEqualTo(expected);
        return response.getContentAsString().isBlank()?json.nullNode():json.readTree(response.getContentAsString());
    }
    String login(String id,String pass) throws Exception {return call("POST","/api/auth/login",null,Map.of("id",id,"password",pass),200).get("token").asText();}
    @Test @Order(10) void dashboardTasksStayWithTheirOwner() throws Exception {
        String path = "/api/dashboard/tasks";
        var details = Map.of("title", " Prepare next class ", "dueDate", "2027-01-15");
        call("POST", "/api/admin/students", admin, Map.of("name", "Task Student", "loginId", "S003", "subject", "CSE"), 200);
        call("POST", "/api/auth/setup-password", null, Map.of("id", "S003", "password", "task-pass", "confirmPassword", "task-pass"), 200);
        String taskStudent = login("S003", "task-pass");
        for (String owner : List.of(admin, teacher, taskStudent)) {
            String item = path + "/" + call("POST", path, owner, details, 201).get("id").asLong();
            String another = owner.equals(admin) ? teacher : admin;
            assertThat(call("GET", "/api/dashboard/me", another, null, 200).get("tasks")).isEmpty();
            call("PUT", item, another, details, 404);
            call("PATCH", item, another, Map.of("completed", true), 404);
            call("DELETE", item, another, null, 404);
            var created = call("GET", "/api/dashboard/me", owner, null, 200).get("tasks").get(0);
            assertThat(created.get("title").asText()).isEqualTo("Prepare next class");
            assertThat(created.get("due_date").asText()).isEqualTo("2027-01-15");
            call("PATCH", item, owner, Map.of("completed", true), 204);
            call("PUT", item, owner, Map.of("title", "Review materials"), 204);
            var edited = call("GET", "/api/dashboard/me", owner, null, 200).get("tasks").get(0);
            assertThat(edited.get("completed").asBoolean()).isTrue();
            assertThat(edited.get("due_date").isNull()).isTrue();
            assertThat(edited.get("title").asText()).isEqualTo("Review materials");
            call("PATCH", item, owner, Map.of("completed", false), 204);
            call("DELETE", item, owner, null, 204);
            assertThat(call("GET", "/api/dashboard/me", owner, null, 200).get("tasks")).isEmpty();
        }
        call("POST", path, admin, Map.of("title", " "), 400);
        call("POST", path, admin, Map.of("title", "Review", "dueDate", "invalid"), 400);
        call("POST", path, null, details, 401);
        long studentId = db.count("SELECT id FROM users WHERE login_id='S003'");
        call("POST", path, taskStudent, details, 201);
        call("DELETE", "/api/admin/students/" + studentId, admin, null, 200);
        assertThat(db.count("SELECT COUNT(*) FROM dashboard_tasks WHERE user_id=?", studentId)).isZero();
    }
    @Test @Order(1) void accountsAndRoleAccessRemainAvailable() throws Exception {
        assertThat(db.count("SELECT COUNT(*) FROM users")).isEqualTo(1);assertThat(db.count("SELECT COUNT(*) FROM sections")).isEqualTo(100);
        admin=login("admin","test-admin");
        call("POST","/api/admin/teachers",admin,Map.of("name","Teacher","loginId","T001","departmentCode","BBA"),200);
        for(String id:List.of("S001","S002"))call("POST","/api/admin/students",admin,Map.of("name","Student","loginId",id,"subject","BBA"),200);
        for(String id:List.of("T001","S001","S002"))call("POST","/api/auth/setup-password",null,Map.of("id",id,"password",id+"-pass","confirmPassword",id+"-pass"),200);
        teacher=login("T001","T001-pass");student=login("S001","S001-pass");other=login("S002","S002-pass");
        call("GET","/api/admin/students",student,null,403);call("GET","/api/teacher/courses",student,null,403);
    }
    @Test @Order(2) void teachersAndAdminsPrepareAnAdvisingWindow() throws Exception {
        first=db.count("SELECT s.id FROM sections s JOIN courses c ON c.id=s.course_id WHERE c.code='BBA101' AND s.section_no='1'");
        second=db.count("SELECT s.id FROM sections s JOIN courses c ON c.id=s.course_id WHERE c.code='BBA102' AND s.section_no='1'");
        long course1=db.count("SELECT course_id FROM sections WHERE id=?",first),course2=db.count("SELECT course_id FROM sections WHERE id=?",second);
        call("PUT","/api/admin/offerings/"+second,admin,Map.of("courseId",course2,"sectionNo","1","roomId",2,"capacity",40,"offered",true,"schedules",List.of(Map.of("day","THU","start","20:00","end","21:30"))),200);
        assertThat(call("GET","/api/admin/offerings/"+second+"/schedules",admin,null,200).get(0).get("day").asText()).isEqualTo("THU");
        for(long course:List.of(course1,course2)){
            call("POST","/api/teacher/choices/"+course,teacher,null,200);call("POST","/api/teacher/choices/"+course+"/confirm",teacher,null,200);
            long choice=db.count("SELECT id FROM teacher_course_choices WHERE teacher_id=(SELECT id FROM users WHERE login_id='T001') AND course_id=?",course);
            call("POST","/api/admin/teacher-choices/"+choice+"/assign",admin,Map.of("sectionId",course==course1?first:second),200);
        }
        var teachingSchedule = call("GET", "/api/dashboard/me", teacher, null, 200).get("routine");
        var teachingCourses = new HashSet<String>();
        teachingSchedule.forEach(session -> teachingCourses.add(session.get("code").asText()));
        assertThat(teachingCourses).containsExactlyInAnyOrder("BBA101", "BBA102");
        assertThat(teachingSchedule.toString()).contains("\"day\":\"THU\"", "\"start_time\":\"20:00:00\"");
        window=call("POST","/api/admin/windows",admin,Map.of("name","Core Window","startAt",LocalDateTime.now().plusMinutes(10).toString(),"sectionIds",List.of(first,second)),200).get("id").asLong();
        call("POST","/api/admin/windows/"+window+"/open",admin,null,200);
        assertThat(call("GET","/api/advising/courses",student,null,200).size()).isEqualTo(2);
    }
    @Test @Order(3) void preAdvisingSearchAndShortlistDoNotReserveSeats() throws Exception {
        String path="/api/pre-advising";
        call("GET",path+"/offered?courseCode=BBA101",null,null,401);
        call("GET",path+"/my-list",teacher,null,403);
        assertThat(call("GET",path+"/offered",student,null,200)).isEmpty();
        var matching=call("GET",path+"/offered?dept=bba&courseCode=bba101&faculty=teacher",student,null,200);
        assertThat(matching.size()).isEqualTo(1);
        assertThat(matching.get(0).get("id").asLong()).isEqualTo(first);
        assertThat(call("GET",path+"/suggest?type=courseCode&q=bba101",student,null,200).get(0).asText()).isEqualTo("BBA101");
        call("GET",path+"/suggest?type=unknown&q=bba",student,null,400);

        long overlapping=db.count("SELECT MIN(id) FROM sections WHERE semester_id=? AND is_offered=TRUE AND id NOT IN (?,?)",db.semester(),first,second);
        db.exec("DELETE FROM section_schedules WHERE section_id=?",overlapping);
        db.exec("INSERT INTO section_schedules(section_id,day,start_time,end_time) SELECT ?,day,start_time,end_time FROM section_schedules WHERE section_id=?",overlapping,first);
        var selection=Map.of("sectionId",first);
        call("POST",path+"/add",student,selection,200);
        call("POST",path+"/add",student,selection,200);
        assertThat(call("GET",path+"/my-list",student,null,200).size()).isEqualTo(1);
        assertThat(call("GET",path+"/my-list",other,null,200)).isEmpty();
        call("DELETE",path+"/"+first,other,null,200);
        assertThat(call("GET","/api/advising/state",student,null,200).get("preAdvising").get(0).get("id").asLong()).isEqualTo(first);
        assertThat(call("POST",path+"/add",student,Map.of("sectionId",overlapping),200).get("warnings").toString())
                .contains("overlaps another course");
        assertThat(db.count("SELECT COUNT(*) FROM advising_holds")).isZero();
        assertThat(db.count("SELECT SUM(seats_taken) FROM sections")).isZero();
        call("DELETE","/api/admin/offerings/"+overlapping,admin,null,200);
        assertThat(db.count("SELECT COUNT(*) FROM pre_advising_list WHERE section_id=?",overlapping)).isZero();
        call("POST",path+"/add",student,Map.of("sectionId",overlapping),400);
        call("DELETE",path+"/"+first,student,null,200);
        assertThat(call("GET",path+"/my-list",student,null,200)).isEmpty();
    }
    @Test @Order(4) void confirmationAndDropOnlyChangeEnrollmentRoutineAndSeats() throws Exception {
        long hold=call("POST","/api/advising/select",student,Map.of("sectionId",first),200).get("id").asLong();
        assertThat(call("POST","/api/advising/select",student,Map.of("sectionId",first),200).get("id").asLong()).isEqualTo(hold);
        assertThat(db.count("SELECT seats_taken FROM sections WHERE id=?",first)).isEqualTo(1);
        call("POST","/api/advising/confirm",other,Map.of("holdId",hold),404);
        call("POST","/api/advising/confirm",student,Map.of("holdId",hold),200);call("POST","/api/advising/confirm",student,Map.of("holdId",hold),200);
        long secondHold=call("POST","/api/advising/select",student,Map.of("sectionId",second),200).get("id").asLong();
        call("POST","/api/advising/confirm",student,Map.of("holdId",secondHold),200);
        assertThat(call("GET","/api/routine/me",student,null,200).size()).isEqualTo(2);
        var bill=call("GET","/api/payment/invoice",student,null,200);
        assertThat(bill.get("items").size()).isEqualTo(2);
        assertThat(bill.get("invoices").get(0).get("total_amount").asDouble()).isEqualTo(30000);
        long item=db.count("SELECT i.id FROM invoice_items i JOIN enrollments e ON e.id=i.enrollment_id WHERE e.section_id=?",first);
        var selected=Map.of("itemIds",List.of(item,item));
        var checkout=call("POST","/api/payment/initiate",student,selected,200);
        long pendingPayment=checkout.get("paymentId").asLong();
        assertThat(checkout.get("redirectUrl").asText()).isEqualTo("/mock-gateway.html?payment="+pendingPayment);
        call("GET","/api/payment/session/"+pendingPayment,other,null,404);
        call("GET","/api/payment/receipt/"+pendingPayment,other,null,404);
        call("GET","/api/payment/invoice",teacher,null,403);
        call("POST","/api/payment/initiate",student,selected,400);
        call("POST","/api/drop/confirm",student,Map.of("sectionIds",List.of(first),"reason","Pending payment"),400);
        call("POST","/api/payment/mock/success",other,Map.of("paymentId",pendingPayment,"method","Card"),404);
        assertThat(call("POST","/api/payment/mock/fail",student,Map.of("paymentId",pendingPayment,"method","Card"),200).get("status").asText()).isEqualTo("FAILED");
        long cancellation=call("POST","/api/payment/initiate",student,selected,200).get("paymentId").asLong();
        assertThat(call("POST","/api/payment/mock/cancel",student,Map.of("paymentId",cancellation,"method","bKash"),200).get("status").asText()).isEqualTo("CANCELLED");
        long successful=call("POST","/api/payment/initiate",student,selected,200).get("paymentId").asLong();
        var outcome=Map.of("paymentId",successful,"method","Nagad");
        call("POST","/api/payment/mock/success",student,outcome,200);
        assertThat(call("POST","/api/payment/mock/fail",student,outcome,200).get("status").asText()).isEqualTo("SUCCESS");
        var receipt=call("GET","/api/payment/receipt/"+successful,student,null,200);
        assertThat(receipt.get("payment").get("amount").asDouble()).isEqualTo(15000);
        assertThat(receipt.get("items").size()).isEqualTo(1);
        assertThat(call("GET","/api/rules/current",student,null,200).get("bands").isEmpty()).isFalse();
        call("POST","/api/drop/confirm",student,Map.of("sectionIds",List.of(first),"reason","Schedule change"),200);
        assertThat(db.count("SELECT seats_taken FROM sections WHERE id=?",first)).isZero();
        assertThat(call("GET","/api/admin/payments?q=S001",admin,null,200).get("refunds").get(0).get("id").asLong()).isEqualTo(item);
        call("POST","/api/admin/refunds/"+item+"/complete",student,Map.of("cashPaid",true),403);
        call("POST","/api/admin/refunds/"+item+"/complete",admin,Map.of("cashPaid",false),400);
        call("POST","/api/admin/refunds/"+item+"/complete",admin,Map.of("cashPaid",true,"note","Mock refund"),200);
        call("POST","/api/admin/refunds/"+item+"/complete",admin,Map.of("cashPaid",true),200);
        assertThat(db.count("SELECT COUNT(*) FROM refund_records WHERE invoice_item_id=?",item)).isEqualTo(1);
        call("POST","/api/drop/confirm",student,Map.of("sectionIds",List.of(second),"reason","Too few credits"),400);
        long pending=call("POST","/api/advising/select",other,Map.of("sectionId",first),200).get("id").asLong();
        call("DELETE","/api/admin/windows/"+window,admin,null,200);
        assertThat(db.one("SELECT status FROM advising_holds WHERE id=?",pending).get("status")).isEqualTo("EXPIRED");
        assertThat(call("GET","/api/routine/me",student,null,200).size()).isEqualTo(1);
    }
    @Test @Order(5) void obsoleteBackendEndpointsAreRemoved() throws Exception {
        call("GET","/api/perf/db",student,null,404);
        call("GET","/api/admin/loadtest/tokens",admin,null,404);
        for(String route:List.of("/api/admin/cache/clear","/api/admin/seat/reconcile","/api/admin/seed"))call("POST",route,admin,Map.of(),404);
        call("POST","/api/teacher/grades/publish",teacher,Map.of(),404);
        call("POST","/api/teacher/grades/calculate",teacher,Map.of(),404);
    }
    @Test @Order(6) void theWorkspacePagesAndLoginAreAvailable() throws Exception {
        for(String page:List.of("teacher/dashboard","teacher/course-selection","teacher/my-courses","teacher/attendance","teacher/grade-entry","admin/dashboard","admin/teachers","admin/students","admin/teacher-requests","admin/offerings","admin/advising-control","admin/alumni-card","admin/permissions","admin/routine","admin/audit","student/dashboard","student/pre-advising","student/advising","student/routine","student/drop","student/grade-report","login"))assertThat(mvc.perform(get("/"+page+".html")).andReturn().getResponse().getStatus()).as(page).isEqualTo(200);
        for(String page:List.of("mock-gateway","admin/payments","student/rules","student/payment","student/payment-receipt","student/profile","teacher/profile"))assertThat(mvc.perform(get("/"+page+".html")).andReturn().getResponse().getStatus()).as(page).isEqualTo(200);
        assertThat(mvc.perform(get("/admin/cache-performance.html")).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test @Order(7) void permissionDefaultsAndIndividualOverridesAreEnforced() throws Exception {
        String permissions="/api/admin/permissions";
        String gradebook="/api/teacher/sections/"+first+"/gradebook";
        call("GET",permissions,null,null,401);
        call("GET",permissions,student,null,403);
        call("POST",permissions,teacher,Map.of(),403);
        assertThat(call("GET",permissions,admin,null,200).get("roles").size()).isEqualTo(4);
        long grade=db.count("SELECT id FROM permissions WHERE code='GRADE_ENTRY'");
        long advising=db.count("SELECT id FROM permissions WHERE code='ADVISING_ACCESS'");
        long courseChoice=db.count("SELECT id FROM permissions WHERE code='COURSE_CHOICE'");

        call("POST",permissions,admin,Map.of("permissionId",grade,"role","STUDENT","allowed",true),400);
        call("POST",permissions,admin,Map.of("permissionId",grade,"loginId","S001","allowed",true),400);
        call("POST",permissions,admin,Map.of("permissionId",grade,"loginId","admin","allowed",false),400);
        call("POST",permissions,admin,Map.of("permissionId",grade,"role","TEACHER"),400);
        call("POST",permissions,admin,Map.of("permissionId",grade,"role","TEACHER","allowed",false),200);
        seed.run();
        call("GET",gradebook,teacher,null,403);
        call("POST","/api/teacher/grades/save",teacher,Map.of("sectionId",first),403);
        call("GET","/api/teacher/courses",teacher,null,200);
        call("POST",permissions,admin,Map.of("permissionId",grade,"loginId","T001","allowed",true),200);
        call("GET",gradebook,teacher,null,200);
        call("POST",permissions,admin,Map.of("permissionId",grade,"loginId","T001","allowed",false),200);
        call("POST",permissions,admin,Map.of("permissionId",grade,"role","TEACHER","allowed",true),200);
        call("GET",gradebook,teacher,null,403);
        var history=call("GET",permissions,admin,null,200).get("history");
        assertThat(history.size()).isEqualTo(2);
        assertThat(history.get(0).get("allowed").asBoolean()).isFalse();
        assertThat(history.get(1).get("revoked_at").isNull()).isFalse();

        call("POST",permissions,admin,Map.of("permissionId",courseChoice,"role","TEACHER","allowed",false),200);
        call("GET","/api/teacher/courses",teacher,null,403);
        call("POST","/api/teacher/choices/confirm",teacher,null,403);
        call("GET","/api/teacher/sections",teacher,null,200);

        call("POST",permissions,admin,Map.of("permissionId",advising,"loginId","S001","allowed",false),200);
        call("GET","/api/advising/state",student,null,403);
        call("GET","/api/pre-advising/my-list",student,null,403);
        call("GET","/api/drop/eligible",student,null,403);
        call("GET","/api/routine/me",student,null,200);
        call("GET","/api/advising/state",other,null,200);
        long studentId=db.count("SELECT id FROM users WHERE login_id='S001'");
        call("DELETE","/api/admin/students/"+studentId,admin,null,200);
        assertThat(db.count("SELECT COUNT(*) FROM user_permission_grants WHERE user_id=?",studentId)).isZero();
    }

    @Test @Order(8) void auditHistoryPaginatesAndIsVisibleOnlyToAdmins() throws Exception {
        String path = "/api/admin/audit";
        call("GET", path, null, null, 401);
        call("GET", path, teacher, null, 403);
        call("GET", path, other, null, 403);
        long actor = db.count("SELECT id FROM users WHERE login_id='admin'");
        for (int entry = 0; entry < 25; entry++) db.audit(actor, "TEST_AUDIT", "section", first, "Entry " + entry);
        db.audit(null, "TEST_AUDIT", "section", first, "System entry");

        var initial = call("GET", path, admin, null, 200);
        assertThat(initial.get("page").asLong()).isEqualTo(1);
        assertThat(initial.get("total").asLong()).isEqualTo(db.count("SELECT COUNT(*) FROM audit_logs"));
        var items = initial.get("items");
        assertThat(items.size()).isEqualTo(25);
        assertThat(items.get(0).get("detail").asText()).isEqualTo("System entry");
        assertThat(items.get(0).get("actor").isNull()).isTrue();
        assertThat(items.get(1).get("actor").asText()).isNotBlank();
        var next = call("GET", path + "?page=2", admin, null, 200);
        assertThat(next.get("items").get(0).get("id").asLong()).isLessThan(items.get(24).get("id").asLong());
        var last = call("GET", path + "?page=9223372036854775807", admin, null, 200);
        assertThat(last.get("page").asLong()).isEqualTo(initial.get("pages").asLong());
    }

    @Test @Order(9) void profilesAreRoleScopedAndVisibleInAdminDetails() throws Exception {
        String path = "/api/profile/me";
        long studentId = db.count("SELECT id FROM users WHERE login_id='S002'");
        long teacherId = db.count("SELECT id FROM users WHERE login_id='T001'");
        call("GET", path, null, null, 401);
        call("GET", path, admin, null, 403);
        call("PUT", path, admin, Map.of("fullName", "Admin"), 403);
        var blank = call("GET", path, other, null, 200);
        assertThat(blank.get("full_name").asText()).isEqualTo("Student");
        assertThat(blank.get("email").isNull()).isTrue();
        assertThat(blank.get("blood_group").isNull()).isTrue();

        var details = new LinkedHashMap<>(Map.of("fullName", "  Updated Student  ",
                "permanentAddress", "House 4\nRajshahi", "presentAddress", "Dhaka",
                "mobileNumber", "+880 1712-345678", "email", "student@example.test", "bloodGroup", "AB+",
                "fatherName", "Father's Name", "motherName", "Mother's Name"));
        var saved = call("PUT", path, other, details, 200);
        assertThat(saved.get("full_name").asText()).isEqualTo("Updated Student");
        assertThat(saved.get("blood_group").asText()).isEqualTo("AB+");
        assertThat(call("GET", "/api/auth/me", other, null, 200).get("full_name").asText()).isEqualTo("Updated Student");
        var studentView = call("GET", "/api/admin/students/" + studentId, admin, null, 200).get("profile");
        assertThat(studentView.get("permanent_address").asText()).isEqualTo("House 4\nRajshahi");
        assertThat(studentView.get("present_address").asText()).isEqualTo("Dhaka");
        assertThat(studentView.get("mobile_number").asText()).isEqualTo("+880 1712-345678");
        assertThat(studentView.get("email").asText()).isEqualTo("student@example.test");
        assertThat(studentView.get("blood_group").asText()).isEqualTo("AB+");
        assertThat(studentView.get("father_name").asText()).isEqualTo("Father's Name");
        assertThat(studentView.get("mother_name").asText()).isEqualTo("Mother's Name");

        var teacherBefore = call("GET", path, teacher, null, 200);
        assertThat(teacherBefore.get("login_id").asText()).isEqualTo("T001");
        assertThat(teacherBefore.get("email").isNull()).isTrue();
        call("PUT", path, teacher, Map.of("fullName", "Wrong Name", "fatherName", "Inapplicable"), 400);
        call("PUT", path, teacher, Map.of("fullName", "Wrong Name", "email", "invalid"), 400);
        call("PUT", path, teacher, Map.of("fullName", "Wrong Name", "bloodGroup", "X+"), 400);
        assertThat(call("GET", path, teacher, null, 200).get("full_name").asText()).isEqualTo("Teacher");

        call("PUT", path, teacher, Map.of("fullName", "Updated Teacher", "presentAddress", "Mirpur",
                "permanentAddress", "Sylhet", "email", "teacher@example.test", "mobileNumber", "01711111111",
                "bloodGroup", "O-"), 200);
        var teacherView = call("GET", "/api/admin/teachers/" + teacherId, admin, null, 200).get("profile");
        assertThat(teacherView.get("email").asText()).isEqualTo("teacher@example.test");
        assertThat(teacherView.get("present_address").asText()).isEqualTo("Mirpur");
        for (var profile : List.of(call("GET", path, teacher, null, 200), teacherView)) {
            assertThat(profile.get("full_name").asText()).isEqualTo("Updated Teacher");
            assertThat(profile.get("blood_group").asText()).isEqualTo("O-");
            assertThat(profile.has("father_name") || profile.has("mother_name")).isFalse();
        }
        call("GET", "/api/admin/students/" + studentId, teacher, null, 403);
        call("GET", "/api/admin/teachers/" + teacherId, other, null, 403);
        assertThat(call("GET", path, other, null, 200).get("email").asText()).isEqualTo("student@example.test");

        details.put("email", " ");
        details.put("bloodGroup", "");
        call("PUT", path, other, details, 200);
        var cleared = call("GET", path, other, null, 200);
        assertThat(cleared.get("email").isNull()).isTrue();
        assertThat(cleared.get("blood_group").isNull()).isTrue();
        assertThat(db.count("SELECT COUNT(*) FROM account_profiles WHERE user_id=?", studentId)).isEqualTo(1);
        call("DELETE", "/api/admin/students/" + studentId, admin, null, 200);
        assertThat(db.count("SELECT COUNT(*) FROM account_profiles WHERE user_id=?", studentId)).isZero();
    }
}

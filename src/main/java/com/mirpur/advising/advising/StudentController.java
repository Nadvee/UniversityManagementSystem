package com.mirpur.advising.advising;
import com.mirpur.advising.grade.GradeReportService;
import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api") public class StudentController {
    private final StudentService service;
    private final GradeReportService grades;
    public StudentController(StudentService service, GradeReportService grades) { this.service=service; this.grades=grades; }
    @GetMapping("/dashboard/me") public Object dashboard() { return service.dashboard(); }
    @GetMapping("/advising/state") public Object state() { return service.state(); }
    @GetMapping("/advising/courses") public Object courses() { return service.courses(); }
    @PostMapping("/advising/select") public Object select(@RequestBody Map<String,Object> body) { return service.select(body); }
    @PostMapping("/advising/confirm") public Object confirm(@RequestBody Map<String,Object> body) { return service.confirm(body); }
    @DeleteMapping("/advising/hold/{id}") public void remove(@PathVariable long id) { service.remove(id); }
    @GetMapping("/routine/me") public Object routine() { return service.routine(); }
    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/rules/current") public Object rules() { return service.rules(); }
    @GetMapping("/drop/eligible") public Object eligible() { return service.eligible(); }
    @PostMapping("/drop/confirm") public Object drop(@RequestBody StudentService.DropRequest body) { return service.drop(body); }
    @PreAuthorize("hasRole('STUDENT')")
    @GetMapping("/grades") public GradeReportService.Report grades(@RequestParam(required=false) Long semesterId) { return grades.studentReport(semesterId); }
}

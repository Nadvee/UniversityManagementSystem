package com.mirpur.advising.teacher;

import com.mirpur.advising.grade.GradebookService;
import com.mirpur.advising.grade.GradebookService.Calculation;
import com.mirpur.advising.grade.GradebookService.Gradebook;
import com.mirpur.advising.grade.GradebookService.MarksSubmission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher")
public class TeacherGradebookController {
    private final GradebookService gradebook;

    public TeacherGradebookController(GradebookService gradebook) {
        this.gradebook = gradebook;
    }

    @GetMapping("/sections/{section}/gradebook")
    public Gradebook view(@PathVariable long section) {
        return gradebook.view(section);
    }

    @PostMapping("/grades/save")
    public Gradebook save(@RequestBody MarksSubmission submission) {
        return gradebook.save(submission);
    }

    @PostMapping("/grades/calculate")
    public Gradebook calculate(@RequestBody Calculation calculation) {
        return gradebook.calculate(calculation);
    }
}

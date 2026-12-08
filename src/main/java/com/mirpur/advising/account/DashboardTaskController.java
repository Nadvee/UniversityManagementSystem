package com.mirpur.advising.account;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard/tasks")
public class DashboardTaskController {
    public record Completion(Boolean completed) {}

    private final DashboardTaskService tasks;

    public DashboardTaskController(DashboardTaskService tasks) {
        this.tasks = tasks;
    }

    @PostMapping("")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Long> create(@RequestBody DashboardTaskService.Details details) {
        return Map.of("id", tasks.create(details));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void edit(@PathVariable long id, @RequestBody DashboardTaskService.Details details) {
        tasks.edit(id, details);
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@PathVariable long id, @RequestBody Completion change) {
        tasks.complete(id, change.completed());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        tasks.delete(id);
    }
}

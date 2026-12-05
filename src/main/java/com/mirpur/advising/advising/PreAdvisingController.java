package com.mirpur.advising.advising;

import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/pre-advising")
@PreAuthorize("hasRole('STUDENT') and @access.allowed(T(com.mirpur.advising.shared.security.FeaturePermission).ADVISING_ACCESS)")
public class PreAdvisingController {
    public record Selection(long sectionId) {}

    private final PreAdvisingService service;

    public PreAdvisingController(PreAdvisingService service) {
        this.service = service;
    }

    @GetMapping("/offered")
    public List<Map<String, Object>> offered(@RequestParam Map<String, String> filters) {
        return service.offered(filters);
    }

    @GetMapping("/suggest")
    public List<String> suggest(@RequestParam String type, @RequestParam(defaultValue = "") String q) {
        return service.suggest(type, q);
    }

    @GetMapping("/my-list")
    public List<Map<String, Object>> saved() {
        return service.saved();
    }

    @PostMapping("/add")
    public Map<String, Object> add(@RequestBody Selection selection) {
        return service.add(selection.sectionId());
    }

    @DeleteMapping("/{id}")
    public void remove(@PathVariable long id) {
        service.remove(id);
    }
}

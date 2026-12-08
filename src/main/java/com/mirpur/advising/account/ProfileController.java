package com.mirpur.advising.account;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
@PreAuthorize("hasAnyRole('STUDENT','TEACHER')")
public class ProfileController {
    private final ProfileService service;

    public ProfileController(ProfileService service) {
        this.service = service;
    }

    @GetMapping("/me")
    public Map<String, Object> ownProfile() {
        return service.ownProfile();
    }

    @PutMapping("/me")
    public Map<String, Object> update(@RequestBody ProfileService.Update update) {
        return service.update(update);
    }
}

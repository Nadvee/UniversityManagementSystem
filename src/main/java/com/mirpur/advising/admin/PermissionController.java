package com.mirpur.advising.admin;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/permissions")
public class PermissionController {
    private final PermissionService permissions;

    public PermissionController(PermissionService permissions) {
        this.permissions = permissions;
    }

    @GetMapping("")
    public PermissionService.Overview overview() {
        return permissions.overview();
    }

    @PostMapping("")
    public Map<String, String> update(@RequestBody PermissionService.Update update) {
        return permissions.update(update);
    }
}

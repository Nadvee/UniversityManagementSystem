package com.mirpur.advising.admin;

import com.mirpur.advising.shared.security.Access;
import com.mirpur.advising.shared.security.FeaturePermission;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.number;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;
import static com.mirpur.advising.shared.db.JdbcDatabase.str;

@Service
public class PermissionService {
    public record Update(Long permissionId, String role, String loginId, Boolean allowed) {}
    public record Overview(List<Map<String, Object>> roles, List<Map<String, Object>> history) {}

    private final PermissionRepository db;
    private final Access access;

    public PermissionService(PermissionRepository db, Access access) {
        this.db = db;
        this.access = access;
    }

    @Transactional(readOnly = true)
    public Overview overview() {
        return new Overview(db.matrix().stream().filter(this::supported).toList(),
                db.history().stream().filter(this::supported).toList());
    }

    @Transactional
    public Map<String, String> update(Update change) {
        require(change.permissionId() != null && change.allowed() != null, "Choose a permission and an action.");
        String role = Objects.toString(change.role(), "").trim();
        String login = Objects.toString(change.loginId(), "").trim();
        require(role.isEmpty() != login.isEmpty(), "Choose either a role or a student or teacher ID.");
        long permission = change.permissionId();
        var feature = FeaturePermission.find(db.code(permission))
                .orElseThrow(() -> new IllegalArgumentException("This feature is unavailable."));
        long admin = access.id();
        if (login.isEmpty()) {
            require(feature.role().equals(role), "This permission does not apply to that role.");
            db.setRole(role, permission, change.allowed());
        } else {
            var user = db.lockRecipient(login);
            require(feature.role().equals(str(user, "role")), "This permission does not apply to that account.");
            db.setIndividual(number(user, "id"), permission, change.allowed(), admin);
        }
        db.audit(admin, change.allowed() ? "GRANT_PERMISSION" : "REVOKE_PERMISSION", "permission", permission,
                feature.name() + " for " + (login.isEmpty() ? role : login));
        return Map.of("message", "Permission updated.");
    }

    private boolean supported(Map<String, Object> row) {
        return FeaturePermission.find(str(row, "code")).filter(feature -> feature.role().equals(str(row, "role"))).isPresent();
    }
}

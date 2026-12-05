package com.mirpur.advising.admin;

import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;
import com.mirpur.advising.shared.security.FeaturePermission;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class PermissionRepository extends BaseRepository {
    public PermissionRepository(JdbcDatabase database) {
        super(database);
    }

    public void seed(FeaturePermission feature) {
        database.exec("""
                INSERT INTO permissions(code,description) VALUES(?,?)
                ON DUPLICATE KEY UPDATE description=?
                """, feature.name(), feature.description(), feature.description());
        long id = database.count("SELECT id FROM permissions WHERE code=?", feature.name());
        database.exec("""
                INSERT INTO role_permissions(role,permission_id,enabled) VALUES(?,?,TRUE)
                ON DUPLICATE KEY UPDATE permission_id=?
                """, feature.role(), id, id);
    }

    public List<Map<String, Object>> matrix() {
        return database.list("""
                SELECT r.role,r.permission_id,r.enabled,p.code,p.description FROM role_permissions r
                JOIN permissions p ON p.id=r.permission_id ORDER BY r.role,p.code
                """);
    }

    public List<Map<String, Object>> history() {
        return database.list("""
                SELECT g.allowed,g.granted_at,g.revoked_at,u.login_id,u.role,p.code,a.full_name AS actor
                FROM user_permission_grants g JOIN users u ON u.id=g.user_id JOIN users a ON a.id=g.granted_by
                JOIN permissions p ON p.id=g.permission_id ORDER BY g.id DESC LIMIT 100
                """);
    }

    public String code(long permission) {
        return JdbcDatabase.str(database.one("SELECT code FROM permissions WHERE id=?", permission), "code");
    }

    public Map<String, Object> lockRecipient(String login) {
        return database.one("SELECT id,role FROM users WHERE login_id=? FOR UPDATE", login);
    }

    public void setRole(String role, long permission, boolean allowed) {
        database.exec("UPDATE role_permissions SET enabled=? WHERE role=? AND permission_id=?", allowed, role, permission);
    }

    public void setIndividual(long user, long permission, boolean allowed, long admin) {
        database.exec("""
                UPDATE user_permission_grants SET revoked_at=CURRENT_TIMESTAMP
                WHERE user_id=? AND permission_id=? AND revoked_at IS NULL
                """, user, permission);
        database.exec("""
                INSERT INTO user_permission_grants(user_id,permission_id,allowed,granted_by) VALUES(?,?,?,?)
                """, user, permission, allowed, admin);
    }
}

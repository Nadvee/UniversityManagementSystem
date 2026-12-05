package com.mirpur.advising.account;

import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;

import java.util.*;
import org.springframework.stereotype.Repository;

@Repository public class AccessRepository extends BaseRepository {
    public AccessRepository(JdbcDatabase database) {
        super(database);
    }
    public Map < String, Object > userRoleRecord(Object ... args) {
        return database.one("SELECT role FROM users WHERE id=?", args);
    }

    public boolean allows(long user, String role, String code) {
        return database.count("""
                SELECT COUNT(*) FROM users u JOIN permissions p ON p.code=?
                LEFT JOIN role_permissions r ON r.role=u.role AND r.permission_id=p.id
                WHERE u.id=? AND u.role=? AND u.active=TRUE AND COALESCE((
                    SELECT g.allowed FROM user_permission_grants g
                    WHERE g.user_id=u.id AND g.permission_id=p.id AND g.revoked_at IS NULL
                    ORDER BY g.id DESC LIMIT 1
                ),r.enabled,FALSE)=TRUE
                """, code, user, role) > 0;
    }
}

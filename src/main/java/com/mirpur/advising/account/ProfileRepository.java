package com.mirpur.advising.account;

import com.mirpur.advising.shared.db.BaseRepository;
import com.mirpur.advising.shared.db.JdbcDatabase;
import jakarta.annotation.PostConstruct;
import java.util.Map;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Repository;

@Repository
@DependsOnDatabaseInitialization
public class ProfileRepository extends BaseRepository {
    public ProfileRepository(JdbcDatabase database) {
        super(database);
    }

    @PostConstruct
    void addBloodGroupIfMissing() {
        if (hasBloodGroupColumn()) return;
        try {
            database.jdbc().execute("ALTER TABLE account_profiles ADD COLUMN blood_group VARCHAR(3)");
        } catch (DataAccessException error) {
            // Another instance may have added the column after this instance checked.
            if (!hasBloodGroupColumn()) throw error;
        }
    }

    private boolean hasBloodGroupColumn() {
        return database.jdbc().query("SELECT * FROM account_profiles WHERE 1=0", rows -> {
            var columns = rows.getMetaData();
            for (int index = 1; index <= columns.getColumnCount(); index++) {
                if ("blood_group".equalsIgnoreCase(columns.getColumnName(index))) return true;
            }
            return false;
        });
    }

    public Map<String, Object> findOwnProfile(long user) {
        return database.one("""
                SELECT u.login_id,u.full_name,u.role,p.permanent_address,p.present_address,
                       p.mobile_number,p.email,p.blood_group,p.father_name,p.mother_name
                FROM users u LEFT JOIN account_profiles p ON p.user_id=u.id
                WHERE u.id=? AND u.active=TRUE AND u.role IN ('STUDENT','TEACHER')
                """, user);
    }

    public Map<String, Object> lockOwner(long user) {
        return database.one("""
                SELECT role,full_name FROM users
                WHERE id=? AND active=TRUE AND role IN ('STUDENT','TEACHER') FOR UPDATE
                """, user);
    }

    public void updateName(long user, String name) {
        database.exec("UPDATE users SET full_name=? WHERE id=?", name, user);
    }

    public void saveDetails(long user, String permanentAddress, String presentAddress, String mobileNumber,
                            String email, String bloodGroup, String fatherName, String motherName) {
        database.exec("""
                INSERT INTO account_profiles(user_id,permanent_address,present_address,mobile_number,email,blood_group,father_name,mother_name)
                VALUES(?,?,?,?,?,?,?,?)
                ON DUPLICATE KEY UPDATE permanent_address=?,present_address=?,mobile_number=?,email=?,blood_group=?,father_name=?,mother_name=?
                """, user, permanentAddress, presentAddress, mobileNumber, email, bloodGroup, fatherName, motherName,
                permanentAddress, presentAddress, mobileNumber, email, bloodGroup, fatherName, motherName);
    }
}

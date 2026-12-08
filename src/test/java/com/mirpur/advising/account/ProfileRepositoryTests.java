package com.mirpur.advising.account;

import com.mirpur.advising.shared.db.JdbcDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.assertj.core.api.Assertions.assertThat;

class ProfileRepositoryTests {
    @Test
    void addsBloodGroupToExistingProfilesAndPreservesSavedDetails() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:profile_upgrade;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE account_profiles (user_id BIGINT PRIMARY KEY, email VARCHAR(254))");
        jdbc.update("INSERT INTO account_profiles(user_id,email) VALUES(?,?)", 1, "existing@example.test");
        var profiles = new ProfileRepository(new JdbcDatabase(jdbc, event -> {}));

        profiles.addBloodGroupIfMissing();
        assertThat(jdbc.queryForObject("SELECT blood_group FROM account_profiles WHERE user_id=1", String.class)).isNull();
        jdbc.update("UPDATE account_profiles SET blood_group='B+' WHERE user_id=1");
        profiles.addBloodGroupIfMissing();

        assertThat(jdbc.queryForObject("SELECT email FROM account_profiles WHERE user_id=1", String.class))
                .isEqualTo("existing@example.test");
        assertThat(jdbc.queryForObject("SELECT blood_group FROM account_profiles WHERE user_id=1", String.class))
                .isEqualTo("B+");
    }
}

package com.mirpur.advising.seed;
import com.mirpur.advising.admin.PermissionRepository;
import com.mirpur.advising.shared.security.FeaturePermission;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
@Component public class SeedRunner implements CommandLineRunner {
    private final DataSeeder data;
    private final PermissionRepository permissions;
    public SeedRunner(DataSeeder data, PermissionRepository permissions) { this.data=data; this.permissions=permissions; }
    @Transactional public void run(String...args) {
        data.seed();
        for (var feature : FeaturePermission.values()) permissions.seed(feature);
    }
}

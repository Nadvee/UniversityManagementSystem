package com.mirpur.advising.seed;
import com.mirpur.advising.admin.PermissionRepository;
import com.mirpur.advising.payment.PaymentService;
import com.mirpur.advising.shared.security.FeaturePermission;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
@Component public class SeedRunner implements CommandLineRunner {
    private final DataSeeder data;
    private final PermissionRepository permissions;
    private final PaymentService payments;
    public SeedRunner(DataSeeder data, PermissionRepository permissions, PaymentService payments) {
        this.data=data; this.permissions=permissions; this.payments=payments;
    }
    @Transactional public void run(String...args) {
        data.seed();
        for (var feature : FeaturePermission.values()) permissions.seed(feature);
        payments.backfill();
    }
}

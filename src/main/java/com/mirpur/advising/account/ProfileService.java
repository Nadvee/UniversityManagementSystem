package com.mirpur.advising.account;

import com.mirpur.advising.catalog.CachedCatalogService;
import com.mirpur.advising.shared.security.Access;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.mirpur.advising.shared.db.JdbcDatabase.require;

@Service
public class ProfileService {
    private static final Set<String> BLOOD_GROUPS = Set.of("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-");

    public record Update(String fullName, String permanentAddress, String presentAddress, String mobileNumber,
                         String email, String bloodGroup, String fatherName, String motherName) {}

    private final ProfileRepository db;
    private final Access access;
    private final CachedCatalogService cache;

    public ProfileService(ProfileRepository db, Access access, CachedCatalogService cache) {
        this.db = db;
        this.access = access;
        this.cache = cache;
    }

    public Map<String, Object> ownProfile() {
        return visibleProfile(access.id());
    }

    @Transactional
    public Map<String, Object> update(Update update) {
        long user = access.id();
        var owner = db.lockOwner(user);
        boolean student = "STUDENT".equals(owner.get("role"));
        String name = optional(update.fullName(), 120, "Full name");
        require(name != null, "Full name is required.");
        String permanentAddress = optional(update.permanentAddress(), 500, "Permanent address");
        String presentAddress = optional(update.presentAddress(), 500, "Present address");
        String mobile = optional(update.mobileNumber(), 32, "Mobile number");
        String email = optional(update.email(), 254, "Email");
        String bloodGroup = optional(update.bloodGroup(), 3, "Blood group");
        String father = optional(update.fatherName(), 120, "Father's name");
        String mother = optional(update.motherName(), 120, "Mother's name");
        require(mobile == null || mobile.matches("\\+?[0-9 ()-]*[0-9][0-9 ()-]*"), "Enter a valid mobile number.");
        require(email == null || email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"), "Enter a valid email address.");
        require(bloodGroup == null || BLOOD_GROUPS.contains(bloodGroup), "Select a valid blood group.");
        require(student || (father == null && mother == null), "Parent names are only available for student profiles.");

        db.saveDetails(user, permanentAddress, presentAddress, mobile, email, bloodGroup, father, mother);
        if (!name.equals(owner.get("full_name"))) {
            db.updateName(user, name);
            if (!student) cache.clear();
        }
        return visibleProfile(user);
    }

    private Map<String, Object> visibleProfile(long user) {
        var profile = db.findOwnProfile(user);
        if (!"STUDENT".equals(profile.get("role"))) {
            profile.remove("father_name");
            profile.remove("mother_name");
        }
        return profile;
    }

    private String optional(String value, int limit, String label) {
        if (value == null || value.isBlank()) return null;
        String text = value.strip();
        require(text.length() <= limit, label + " can be at most " + limit + " characters.");
        return text;
    }
}

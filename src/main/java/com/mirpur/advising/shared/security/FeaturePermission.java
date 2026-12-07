package com.mirpur.advising.shared.security;

import java.util.Arrays;
import java.util.Optional;

public enum FeaturePermission {
    ADVISING_ACCESS("STUDENT", "Pre-Advising, Advising and Semester Drop"),
    PAYMENT_ACCESS("STUDENT", "Tuition and mock payment"),
    COURSE_CHOICE("TEACHER", "Teacher course selection"),
    GRADE_ENTRY("TEACHER", "Teacher grade entry");

    private final String role;
    private final String description;

    FeaturePermission(String role, String description) {
        this.role = role;
        this.description = description;
    }

    public String role() { return role; }
    public String description() { return description; }

    public static Optional<FeaturePermission> find(String code) {
        return Arrays.stream(values()).filter(feature -> feature.name().equals(code)).findFirst();
    }
}

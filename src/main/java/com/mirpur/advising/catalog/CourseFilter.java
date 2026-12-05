package com.mirpur.advising.catalog;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class CourseFilter {
    public enum Field {
        DEPARTMENT("dept", "department"), FACULTY("faculty", "faculty"),
        COURSE_NAME("courseName", "name"), COURSE_CODE("courseCode", "code");

        private final String parameter;
        private final String column;

        Field(String parameter, String column) {
            this.parameter = parameter;
            this.column = column;
        }

        public static Field fromParameter(String parameter) {
            for (var field : values()) {
                if (field.parameter.equals(parameter)) return field;
            }
            throw new IllegalArgumentException("Unknown course filter.");
        }

        public String display(Map<String, Object> row) {
            return Objects.toString(row.get(column), "");
        }

        private String searchable(Map<String, Object> row) {
            String value = display(row);
            if (this == DEPARTMENT) {
                value += " " + Objects.toString(row.get("dept_code"), "") + " " + Objects.toString(row.get("alias"), "");
            }
            return normalize(value);
        }
    }

    private final Map<Field, String> filters = new EnumMap<>(Field.class);

    public CourseFilter(Map<String, String> parameters) {
        for (var field : Field.values()) {
            var value = normalize(parameters.getOrDefault(field.parameter, ""));
            if (!value.isEmpty()) filters.put(field, value);
        }
    }

    public boolean isEmpty() {
        return filters.isEmpty();
    }

    public boolean matches(Map<String, Object> row) {
        return filters.entrySet().stream().allMatch(filter ->
                filter.getKey().searchable(row).contains(filter.getValue()));
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }
}

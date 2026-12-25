package com.example.emb.security;

/**
 * 3-tier RBAC roles for the Equipment & Assignments platform.
 */
public enum Role {
    ADMIN,
    TEACHER,
    STUDENT;

    /**
     * Returns the Spring Security granted authority string (e.g. {@code ROLE_ADMIN}).
     */
    public String authority() {
        return "ROLE_" + name();
    }

    /**
     * Resolves a role from either bare enum name ({@code ADMIN}) or Spring authority ({@code ROLE_ADMIN}).
     */
    public static Role fromName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Role value must not be blank");
        }
        String normalized = value.trim().toUpperCase();
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring("ROLE_".length());
        }
        return Role.valueOf(normalized);
    }
}

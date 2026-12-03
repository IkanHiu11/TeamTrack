package com.example.teamtrack.util;

import java.util.regex.Pattern;

/**
 * Reusable validation helpers for authentication, projects, tasks, and profile forms.
 */
public final class ValidationUtils {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern STUDENT_ID_DIGITS_PATTERN =
            Pattern.compile("^[0-9]+$");

    public static final int MIN_PASSWORD_LENGTH = 6;

    private ValidationUtils() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static boolean isValidEmail(String email) {
        return !isBlank(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= MIN_PASSWORD_LENGTH;
    }

    public static boolean doPasswordsMatch(String password, String confirmPassword) {
        return password != null && password.equals(confirmPassword);
    }

    /**
     * Returns true only when {@code studentId} is non-empty and consists exclusively of ASCII
     * digits {@code 0-9} (letters, spaces, and special characters are rejected).
     */
    public static boolean isValidStudentId(String studentId) {
        return studentId != null
                && !studentId.isEmpty()
                && STUDENT_ID_DIGITS_PATTERN.matcher(studentId).matches();
    }

    /**
     * Returns a clear validation error message for an invalid Student ID, or {@code null} if valid.
     */
    public static String getStudentIdValidationError(String studentId) {
        if (studentId == null || studentId.isEmpty() || studentId.trim().isEmpty()) {
            return "Student ID is required";
        }
        for (int i = 0; i < studentId.length(); i++) {
            char c = studentId.charAt(i);
            if (Character.isWhitespace(c)) {
                return "Student ID must contain digits only (0-9) without spaces";
            }
            if (c < '0' || c > '9') {
                return "Student ID must contain digits only (0-9)";
            }
        }
        return null;
    }

    /**
     * Normalizes a Student ID consistently while preserving leading zeros.
     */
    public static String normalizeStudentId(String studentId) {
        return studentId != null ? studentId.trim() : "";
    }

    public static int clampProgress(int progress) {
        return Math.max(0, Math.min(100, progress));
    }
}

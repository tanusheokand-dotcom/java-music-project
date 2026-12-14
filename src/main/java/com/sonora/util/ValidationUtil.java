package com.sonora.util;

import com.sonora.exception.ValidationException;
import java.util.regex.Pattern;

public final class ValidationUtil {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,32}$");

    private ValidationUtil() {}

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        return value.trim();
    }

    public static String requireEmail(String email) {
        String trimmed = requireNonBlank(email, "Email");
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Please enter a valid email address.");
        }
        return trimmed.toLowerCase();
    }

    public static String requireUsername(String username) {
        String trimmed = requireNonBlank(username, "Username");
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Username must be 3-32 characters (letters, numbers, underscore).");
        }
        return trimmed;
    }

    public static String requirePassword(String password) {
        if (password == null || password.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters.");
        }
        return password;
    }
}

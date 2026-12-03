package com.example.teamtrack.util;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.firestore.FirebaseFirestoreException;

/**
 * Translates Firebase Authentication and Cloud Firestore exceptions into clear user-facing messages.
 */
public final class FirebaseErrorMapper {

    private FirebaseErrorMapper() {
    }

    public static String getErrorMessage(Exception e, String fallbackMessage) {
        if (e == null) {
            return fallbackMessage;
        }
        if (e instanceof FirebaseNetworkException) {
            return "Network error. Please check your internet connection and try again.";
        }
        if (e instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) e).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_EMAIL":
                    return "Please enter a valid email address.";
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL":
                    return "Incorrect email or password. Please verify your credentials.";
                case "ERROR_USER_NOT_FOUND":
                    return "No account found with that email address.";
                case "ERROR_USER_DISABLED":
                    return "This account has been disabled. Contact support for help.";
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return "An account with this email already exists. Try logging in instead.";
                case "ERROR_WEAK_PASSWORD":
                    return "Password is too weak. Please use at least 6 characters.";
                case "ERROR_TOO_MANY_REQUESTS":
                    return "Too many attempts. Please wait a moment and try again.";
                default:
                    return e.getLocalizedMessage() != null ? e.getLocalizedMessage() : fallbackMessage;
            }
        }
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) e).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return "You do not have permission to access or modify this data.";
            }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return "Cloud Firestore is currently unavailable. Please check your connection.";
            }
            if (code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return "The requested record was not found.";
            }
        }
        return e.getLocalizedMessage() != null ? e.getLocalizedMessage() : fallbackMessage;
    }
}

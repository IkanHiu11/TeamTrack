package com.example.teamtrack.repository;

/**
 * Thrown when an attempted Student ID reservation or update conflicts with an existing account.
 */
public class StudentIdConflictException extends RuntimeException {

    public StudentIdConflictException(String message) {
        super(message);
    }
}

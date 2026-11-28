package fr.homestudent.model;

import java.time.Instant;

public record User(long id, String email, String passwordHash, UserRole role,
                   boolean active, ApprovalStatus approvalStatus,
                   int failedAttempts, Instant lockedUntil) {
}

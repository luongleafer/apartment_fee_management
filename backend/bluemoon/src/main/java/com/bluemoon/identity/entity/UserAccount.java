package com.bluemoon.identity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * A board member account (table {@code user_account}, migrations {@code V20261209_1}, {@code V20261212_1}).
 * Residents are not accounts. Accounts are never deleted, only locked. Entity only: controllers return DTOs, and
 * {@code toString} leaves out the password hash so it never reaches a log.
 */
@Entity
@Table(name = "user_account")
@DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = "passwordHash")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(unique = true, length = 100)
    private String email;

    @Column(length = 15)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status;

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    /**
     * Replaces the password hash and records the change timestamp (truncated to whole seconds) so tokens issued
     * earlier are rejected. Every password write (account creation, self-service password change, and admin
     * reset-password) must go through this method instead of setting {@code passwordHash} directly.
     */
    public void changePassword(String newPasswordHash, LocalDateTime changedAt) {
        this.passwordHash = Objects.requireNonNull(newPasswordHash, "newPasswordHash must not be null");
        this.passwordChangedAt = Objects.requireNonNull(changedAt, "changedAt must not be null")
                .truncatedTo(ChronoUnit.SECONDS);
    }
}

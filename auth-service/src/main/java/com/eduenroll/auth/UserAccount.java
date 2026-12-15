package com.eduenroll.auth;

import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "user_accounts")
class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false)
    private Instant createdAt;

    protected UserAccount() {}

    UserAccount(String email, String passwordHash, Role role, Instant createdAt) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = true;
        this.createdAt = createdAt;
    }

    Long id() { return id; }
    String email() { return email; }
    String passwordHash() { return passwordHash; }
    Role role() { return role; }
    boolean enabled() { return enabled; }
    Instant createdAt() { return createdAt; }

    void changePassword(String hash) {
        passwordHash = hash;
    }
}

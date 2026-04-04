package com.example.demoj2ee.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, unique = true)
    private String email;

    private String fullName;

    private String phone;

    private String role = "USER";

    @Column(columnDefinition = "LONGTEXT")
    private String avatar;

    @Column(name = "total_tickets_bought", columnDefinition = "integer default 0")
    private int totalTicketsBought = 0;

    @Column(name = "pele_rank")
    private String peleRank = "GHOUL";

    @Column(name = "active")
    private Boolean active = true;

    @PrePersist
    @PreUpdate
    public void normalizeData() {
        if (role == null || role.isBlank()) {
            role = "USER";
        } else {
            role = role.trim().toUpperCase();
        }

        if (peleRank == null || peleRank.isBlank()) {
            peleRank = "GHOUL";
        }

        if (active == null) {
            active = true;
        }
    }

    @Transient
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }

    @Transient
    public String getDisplayName() {
        if (fullName != null && !fullName.isBlank()) {
            return fullName;
        }
        return username;
    }
}
package org.jsp.LoginAndRegister.Entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_log")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String action;
    private String actor;
    private String targetEmail;

    @Column(length = 1000)
    private String details;

    private LocalDateTime createdAt = LocalDateTime.now();

    public AuditLog() {}

    public AuditLog(String action, String actor, String targetEmail, String details) {
        this.action = action;
        this.actor = actor;
        this.targetEmail = targetEmail;
        this.details = details;
    }

    public Long getId() { return id; }
    public String getAction() { return action; }
    public String getActor() { return actor; }
    public String getTargetEmail() { return targetEmail; }
    public String getDetails() { return details; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

package org.jsp.LoginAndRegister.service;

import org.jsp.LoginAndRegister.Entity.AuditLog;
import org.jsp.LoginAndRegister.Repository.AuditLogRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuditLogService {
    private final AuditLogRepository repository;

    public AuditLogService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public void log(String action, String actor, String targetEmail, String details) {
        repository.save(new AuditLog(action, actor, targetEmail, details));
    }

    public List<AuditLog> recent() {
        return repository.findTop200ByOrderByCreatedAtDesc();
    }
}

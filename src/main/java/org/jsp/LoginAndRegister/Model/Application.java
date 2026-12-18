package org.jsp.LoginAndRegister.Model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long studentId;
    private String certNumber;
    private String purpose;
    private String documentPath;
    private LocalDateTime applyDate;

    // Constructors
    public Application() {}

    public Application(Long studentId, String certNumber, String purpose, String documentPath, LocalDateTime applyDate) {
        this.studentId = studentId;
        this.certNumber = certNumber;
        this.purpose = purpose;
        this.documentPath = documentPath;
        this.applyDate = applyDate;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public String getCertNumber() {
        return certNumber;
    }

    public void setCertNumber(String certNumber) {
        this.certNumber = certNumber;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getDocumentPath() {
        return documentPath;
    }

    public void setDocumentPath(String documentPath) {
        this.documentPath = documentPath;
    }

    public LocalDateTime getApplyDate() {
        return applyDate;
    }

    public void setApplyDate(LocalDateTime applyDate) {
        this.applyDate = applyDate;
    }
}

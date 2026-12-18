package org.jsp.LoginAndRegister.Entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.jsp.LoginAndRegister.Entity.Student; // Adjust package name if different
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.ManyToOne;

@Entity
public class BonafideApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String rollNo;
    private String course;
    private String year;
    private String purpose;
    private String status; // PENDING, APPROVED, REJECTED
    private String documentPath;
    private LocalDateTime applyTimestamp;

    private String certificateNumber; // <- Moved here

    @ManyToOne
    private Student student;

    // getters and setters
}


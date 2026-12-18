package org.jsp.LoginAndRegister.Controller;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.ArrayList;

import java.util.List;

import org.jsp.LoginAndRegister.Entity.Student;
import org.jsp.LoginAndRegister.Repository.StudentRepository;
import org.jsp.LoginAndRegister.Utilities.CertificateGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.jsp.LoginAndRegister.service.AuditLogService;
import org.jsp.LoginAndRegister.service.EmailService;
import org.springframework.core.io.InputStreamResource;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.jsp.LoginAndRegister.Entity.ApprovalStatus;
@Controller

public class SuperAdminController {

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private EmailService emailService;

    @GetMapping("/super-admin/login")
    public String superAdminLogin() {
        return "super_admin_login";
    }

    @GetMapping("/super-admin/dashboard")
    public String dashboard(Model model,
                            @RequestParam(required = false) String query,
                            @RequestParam(required = false) String course,
                            @RequestParam(required = false) String status) {
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase();
        String normalizedCourse = course == null ? "" : course.trim();
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();

        List<Student> filtered = studentRepository.findAll().stream()
                .filter(student -> normalizedQuery.isEmpty()
                        || (student.getFirstname() != null && student.getFirstname().toLowerCase().contains(normalizedQuery))
                        || (student.getLastname() != null && student.getLastname().toLowerCase().contains(normalizedQuery))
                        || (student.getEmail() != null && student.getEmail().toLowerCase().contains(normalizedQuery))
                        || (student.getRollNo() != null && student.getRollNo().toLowerCase().contains(normalizedQuery)))
                .filter(student -> normalizedCourse.isEmpty()
                        || (student.getCourse() != null && student.getCourse().equalsIgnoreCase(normalizedCourse)))
                .filter(student -> normalizedStatus.isEmpty()
                        || (student.getStatus() != null && student.getStatus().equalsIgnoreCase(normalizedStatus)))
                .collect(Collectors.toList());

        model.addAttribute("students", filtered);
        model.addAttribute("allStudents", studentRepository.findAll());
        model.addAttribute("auditLogs", auditLogService.recent());
        model.addAttribute("query", query);
        model.addAttribute("course", course);
        model.addAttribute("status", status);
        return "super_admin_dashboard";
    }

    @PostMapping("/super-admin/students/{id}/password")
    public String resetStudentPassword(@PathVariable Long id,
                                       @RequestParam("password") String password,
                                       RedirectAttributes redirectAttributes) {
        if (password == null || password.trim().length() < 6) {
            redirectAttributes.addFlashAttribute("error", "Password must contain at least 6 characters.");
            return "redirect:/super-admin/dashboard";
        }

        Optional<Student> optionalStudent = studentRepository.findById(id);
        if (optionalStudent.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Student not found.");
            return "redirect:/super-admin/dashboard";
        }

        Student student = optionalStudent.get();
        student.setPassword(passwordEncoder.encode(password.trim()));
        studentRepository.save(student);
        auditLogService.log("PASSWORD_RESET", currentActor(), student.getEmail(), "Super admin replaced the account password");
        redirectAttributes.addFlashAttribute("success",
                "Password updated for " + student.getEmail() + ".");
        return "redirect:/super-admin/dashboard";
    }

    @PostMapping("/super-admin/students/{id}/enabled")
    public String updateEnabled(@PathVariable Long id,
                                @RequestParam boolean enabled,
                                RedirectAttributes redirectAttributes) {
        Optional<Student> optionalStudent = studentRepository.findById(id);
        if (optionalStudent.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Student not found.");
            return "redirect:/super-admin/dashboard";
        }

        Student student = optionalStudent.get();
        student.setEnabled(enabled);
        studentRepository.save(student);
        auditLogService.log(enabled ? "ACCOUNT_ENABLED" : "ACCOUNT_DISABLED",
                currentActor(), student.getEmail(), "Account access status changed");
        redirectAttributes.addFlashAttribute("success",
                "Account " + (enabled ? "enabled" : "disabled") + " for " + student.getEmail() + ".");
        return "redirect:/super-admin/dashboard";
    }

    @PostMapping("/super-admin/students/{id}/role")
    public String updateRole(@PathVariable Long id,
                             @RequestParam String role,
                             RedirectAttributes redirectAttributes) {
        Optional<Student> optionalStudent = studentRepository.findById(id);
        if (optionalStudent.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Student not found.");
            return "redirect:/super-admin/dashboard";
        }

        String normalizedRole = role == null ? "STUDENT" : role.trim().toUpperCase();
        if (normalizedRole.startsWith("ROLE_")) {
            normalizedRole = normalizedRole.substring("ROLE_".length());
        }
        if (!normalizedRole.equals("STUDENT") && !normalizedRole.equals("ADMIN")
                && !normalizedRole.equals("SUPER_ADMIN")) {
            redirectAttributes.addFlashAttribute("error", "Invalid role.");
            return "redirect:/super-admin/dashboard";
        }

        Student student = optionalStudent.get();
        student.setRole(normalizedRole);
        studentRepository.save(student);
        auditLogService.log("ROLE_CHANGED", currentActor(), student.getEmail(), "Role changed to " + normalizedRole);
        redirectAttributes.addFlashAttribute("success", "Role changed to " + normalizedRole + " for " + student.getEmail() + ".");
        return "redirect:/super-admin/dashboard";
    }

    private String currentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? "UNKNOWN" : authentication.getName();
    }

    @PostMapping("/super-admin/students/bulk-approve")
    public String bulkApprove(@RequestParam List<Long> ids,
                              RedirectAttributes redirectAttributes) {
        int count = 0;
        for (Long id : ids) {
            Optional<Student> optionalStudent = studentRepository.findById(id);
            if (optionalStudent.isPresent()) {
                Student student = optionalStudent.get();
                student.setStatus("APPROVED");
                student.setApprovalStatus(ApprovalStatus.APPROVED);
                studentRepository.save(student);
                auditLogService.log("BULK_APPROVED", currentActor(), student.getEmail(), "Application approved in bulk");
                try {
                    emailService.sendStatusEmail(student.getEmail(), "Application approved", "Your bonafide certificate application has been approved.");
                } catch (Exception ignored) {}
                count++;
            }
        }
        redirectAttributes.addFlashAttribute("success", count + " applications approved.");
        return "redirect:/super-admin/applications";
    }

    @PostMapping("/super-admin/students/bulk-reject")
    public String bulkReject(@RequestParam List<Long> ids,
                             @RequestParam(required = false, defaultValue = "Bulk rejected by super admin") String reason,
                             RedirectAttributes redirectAttributes) {
        int count = 0;
        for (Long id : ids) {
            Optional<Student> optionalStudent = studentRepository.findById(id);
            if (optionalStudent.isPresent()) {
                Student student = optionalStudent.get();
                student.setStatus("REJECTED");
                student.setApprovalStatus(ApprovalStatus.REJECTED);
                student.setRejectionReason(reason);
                studentRepository.save(student);
                auditLogService.log("BULK_REJECTED", currentActor(), student.getEmail(), reason);
                try {
                    emailService.sendStatusEmail(student.getEmail(), "Application rejected", "Your application was rejected. Reason: " + reason);
                } catch (Exception ignored) {}
                count++;
            }
        }
        redirectAttributes.addFlashAttribute("warning", count + " applications rejected.");
        return "redirect:/super-admin/applications";
    }

    @GetMapping("/super-admin/backup")
    public ResponseEntity<byte[]> exportBackupCsv() {
        StringBuilder csv = new StringBuilder("ID,Email,Name,Role,Status,ApprovalStatus,Course,RollNo,Year,Purpose,Enabled,DocumentPath,CertificateNumber\n");
        for (Student student : studentRepository.findAll()) {
            csv.append(escapeCsv(student.getId())).append(',')
                    .append(escapeCsv(student.getEmail())).append(',')
                    .append(escapeCsv(((student.getFirstname() == null ? "" : student.getFirstname()) + " "
                            + (student.getLastname() == null ? "" : student.getLastname())).trim())).append(',')
                    .append(escapeCsv(student.getRole())).append(',')
                    .append(escapeCsv(student.getStatus())).append(',')
                    .append(escapeCsv(student.getApprovalStatus())).append(',')
                    .append(escapeCsv(student.getCourse())).append(',')
                    .append(escapeCsv(student.getRollNo())).append(',')
                    .append(escapeCsv(student.getYear())).append(',')
                    .append(escapeCsv(student.getPurpose())).append(',')
                    .append(student.isEnabled()).append(',')
                    .append(escapeCsv(student.getDocumentPath())).append(',')
                    .append(escapeCsv(student.getCertificateNumber())).append('\n');
        }

        auditLogService.log("BACKUP_EXPORT", currentActor(), "ALL_ACCOUNTS", "Student data backup exported");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=student-data-backup.csv")
                .header(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/super-admin/students/export")
    public ResponseEntity<byte[]> exportStudentsCsv() {
        StringBuilder csv = new StringBuilder("ID,Name,Email,Course,Roll No,Status,Role,Enabled\n");
        for (Student student : studentRepository.findAll()) {
            csv.append(escapeCsv(student.getId())).append(',')
                    .append(escapeCsv((student.getFirstname() == null ? "" : student.getFirstname()) + " "
                            + (student.getLastname() == null ? "" : student.getLastname()))).append(',')
                    .append(escapeCsv(student.getEmail())).append(',')
                    .append(escapeCsv(student.getCourse())).append(',')
                    .append(escapeCsv(student.getRollNo())).append(',')
                    .append(escapeCsv(student.getStatus())).append(',')
                    .append(escapeCsv(student.getRole())).append(',')
                    .append(student.isEnabled()).append('\n');
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=students.csv")
                .header(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String escapeCsv(Object value) {
        if (value == null) return "\"\"";
        String text = String.valueOf(value).replace("\"", "\"\"");
        return "\"" + text + "\"";
    }

    @PostMapping("/super-admin/fill-application")
    public String applyOnBehalf(
            @RequestParam String firstname,
            @RequestParam String lastname,
            @RequestParam String email,
            @RequestParam String rollNo,
            @RequestParam String course,
            @RequestParam String year,
            @RequestParam String purpose,
            @RequestParam("document") MultipartFile document,
            RedirectAttributes redirectAttributes
    ) {
        try {
            email = email == null ? "" : email.trim().toLowerCase();
            boolean duplicateRollNo = studentRepository.findAll().stream()
                    .anyMatch(student -> rollNo != null && rollNo.equalsIgnoreCase(student.getRollNo()));
            if (duplicateRollNo) {
                redirectAttributes.addFlashAttribute("error", "Duplicate roll number detected.");
                return "redirect:/super-admin/dashboard";
            }

            Optional<Student> optionalStudent = studentRepository.findByEmail(email);

            if (optionalStudent.isPresent()) {
                Student student = optionalStudent.get();

                // Overriding fields
                student.setFirstname(firstname);
                student.setLastname(lastname);
                student.setRollNo(rollNo);
                student.setCourse(course);
                student.setYear(year);
                student.setPurpose(purpose);
                student.setStatus("PENDING");
                student.setApplyTimestamp(LocalDateTime.now());

                // Save document
                String filename = UUID.randomUUID() + "_" + document.getOriginalFilename();
                Path filePath = Paths.get("uploads", filename);
                Files.copy(document.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
                student.setDocumentPath(filename);

                // Save updated student
                studentRepository.save(student);

                // Generate certificate
                CertificateGenerator.generateCertificate(
                        firstname + " " + lastname,
                        rollNo,
                        course,
                        purpose,
                        year,
                        student.getId()
                );

                redirectAttributes.addFlashAttribute("success", "✅ Application submitted and certificate generated.");
            } else {
                redirectAttributes.addFlashAttribute("error", "❌ Student not found. Only registered students can apply.");
            }
        } catch (IOException e) {
            e.printStackTrace();
            redirectAttributes.addFlashAttribute("error", "❌ Error occurred while saving document.");
        } catch (Exception e) {
            e.printStackTrace();
            redirectAttributes.addFlashAttribute("error", "❌ Certificate generation failed.");
        }

        return "redirect:/super-admin/dashboard";
        
    }
    @GetMapping("/generate-certificate/{id}")
    public ResponseEntity<Resource> generateCertificate(@PathVariable Long id) throws Exception {
        Student student = studentRepository.findById(id).orElse(null);
        if (student != null && "APPROVED".equals(student.getStatus())) {
        	String path = CertificateGenerator.generateCertificate(
        		    student.getFirstname() + " " + student.getLastname(),
        		    student.getRollNo(),
        		    student.getCourse(),
        		    student.getPurpose(),
        		    student.getYear(),
        		    student.getId()
        		);
            // Return PDF to download
            File file = new File(path);
            InputStreamResource resource = new InputStreamResource(new FileInputStream(file));

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment;filename=" + file.getName())
                    .contentType(MediaType.APPLICATION_PDF)
                    .contentLength(file.length())
                    .body(resource);
        }
        

        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
    @GetMapping("/super-admin/pending-students")
    public String showPendingStudents(Model model) {
        List<Student> pending = studentRepository.findByApprovalStatus(ApprovalStatus.PENDING);
        model.addAttribute("students", pending);
        return "pending_students";
    }

    @PostMapping("/super-admin/approve/{id}")
    public String approveStudent(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Student student = studentRepository.findById(id).orElseThrow();
        student.setApprovalStatus(ApprovalStatus.APPROVED);
        student.setEnabled(true);
        student.setStatus("NEW");
        studentRepository.save(student);
        auditLogService.log("STUDENT_APPROVED", currentActor(), student.getEmail(), "Account approved and application access enabled");

        redirectAttributes.addFlashAttribute("success", "✅ Student approved successfully!");
        return "redirect:/super-admin/pending-students";
    }

    @PostMapping("/super-admin/reject/{id}")
    public String rejectStudent(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Optional<Student> studentOpt = studentRepository.findById(id);

        if (studentOpt.isPresent()) {
            Student student = studentOpt.get();

            studentRepository.delete(student); // 💣 Permanently remove from DB
            redirectAttributes.addFlashAttribute("error", "❌ Student rejected and removed from database.");
        } else {
            redirectAttributes.addFlashAttribute("error", "❌ Student not found.");
        }

        return "redirect:/super-admin/pending-students";
    }

    @GetMapping("/super-admin/approved-students")
    public String showApprovedStudents(Model model) {
        List<Student> approvedStudents = studentRepository.findByApprovalStatus(ApprovalStatus.APPROVED);
        model.addAttribute("students", approvedStudents);
        return "approved_students";
    }
 // Approve application
    @PostMapping("/super-admin/applications/{id}/approve")
    public String approveApplication(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Optional<Student> optionalStudent = studentRepository.findById(id);

        if (optionalStudent.isPresent()) {
            Student student = optionalStudent.get();

            if ("APPROVED".equals(student.getStatus())) {
                redirectAttributes.addFlashAttribute("message", "✅ Already approved.");
                return "redirect:/super-admin/applications";
            }

            student.setStatus("APPROVED");
            student.setApplyTimestamp(LocalDateTime.now());

            try {
                String certNumber = "CERT/2025/" + student.getId();
                student.setCertificateNumber(certNumber);

                // Capture the file path returned from the generator
                CertificateGenerator.generateCertificate(
                    student.getFirstname() + " " + student.getLastname(),
                    student.getRollNo(),
                    student.getCourse(),
                    student.getPurpose(),
                    student.getYear(),
                    student.getId()
                );

               

            	// ✅ Save the path in database
            


            } catch (Exception e) {
                redirectAttributes.addFlashAttribute("error", "❌ Error generating certificate.");
                return "redirect:/super-admin/applications";
            }

            studentRepository.save(student);
            auditLogService.log("APPLICATION_APPROVED", currentActor(), student.getEmail(), "Certificate application approved");
            try {
                emailService.sendStatusEmail(student.getEmail(), "Application approved", "Your bonafide certificate application has been approved.");
            } catch (Exception ignored) {}
            redirectAttributes.addFlashAttribute("success", "✅ Application approved and certificate generated.");
        } else {
            redirectAttributes.addFlashAttribute("error", "❌ Student not found.");
        }

        return "redirect:/super-admin/applications";
    }

    // Reject application
    @GetMapping("/super-admin/applications")
    public String viewApplications(Model model) {
        List<Student> allStudents = studentRepository.findAll();

        // Students who have applied
        List<Student> appliedStudents = allStudents.stream()
                .filter(student -> student.getDocumentPath() != null && !student.getDocumentPath().isEmpty())
                .collect(Collectors.toList());

        // Statistics
        long total = appliedStudents.size();
        long approved = appliedStudents.stream().filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus())).count();
        long pending = appliedStudents.stream().filter(s -> "PENDING".equalsIgnoreCase(s.getStatus())).count();

        long rejected = appliedStudents.stream().filter(s -> "REJECTED".equalsIgnoreCase(s.getStatus())).count();
        long reapplied = appliedStudents.stream().filter(s -> "REAPPLIED".equalsIgnoreCase(s.getStatus())).count();
        LocalDateTime twoYearsAgo = LocalDateTime.now().minusYears(2);
        long expiredCertificates = appliedStudents.stream()
                .filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus()))
                .filter(s -> s.getApplyTimestamp() != null && s.getApplyTimestamp().isBefore(twoYearsAgo))
                .count();
        long expiringSoon = appliedStudents.stream()
                .filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus()))
                .filter(s -> s.getApplyTimestamp() != null
                        && s.getApplyTimestamp().isBefore(LocalDateTime.now().minusYears(2).plusMonths(1))
                        && s.getApplyTimestamp().isAfter(twoYearsAgo))
                .count();

        model.addAttribute("students", appliedStudents);
        model.addAttribute("total", total);
        model.addAttribute("approved", approved);
        model.addAttribute("pending", pending);
        model.addAttribute("rejected", rejected);
        model.addAttribute("reapplied", reapplied);
        model.addAttribute("expiredCertificates", expiredCertificates);
        model.addAttribute("expiringSoon", expiringSoon);

        return "superadmin_applications"; // ✅ This should match the Thymeleaf view name
    }

    @PostMapping("/super-admin/applications/{id}/reject")
    public String rejectApplication(@PathVariable Long id,
                                    @RequestParam("reason") String reason,
                                    RedirectAttributes redirectAttributes) {

        Student student = studentRepository.findById(id).orElse(null);

        if (student != null) {
            if ("APPROVED".equalsIgnoreCase(student.getStatus())) {
                redirectAttributes.addFlashAttribute("error", "✅ You cannot reject an already approved application for " + student.getFirstname());
            } else {
                student.setStatus("REJECTED");
                student.setRejectionReason(reason);
                studentRepository.save(student);
                auditLogService.log("APPLICATION_REJECTED", currentActor(), student.getEmail(), reason);
                try {
                    emailService.sendStatusEmail(student.getEmail(), "Application rejected", "Reason: " + reason);
                } catch (Exception ignored) {}
                redirectAttributes.addFlashAttribute("warning", "⚠️ Application rejected for " + student.getFirstname());
            }
        } else {
            redirectAttributes.addFlashAttribute("error", "❌ Student not found.");
        }

        return "redirect:/super-admin/applications";
    }
    @GetMapping("/super-admin/statistics")
    public String getStatistics(Model model) {
        List<Student> students = studentRepository.findAll();

        // ✅ Total Applications
        long totalApplications = students.stream()
            .filter(s -> s.getDocumentPath() != null)
            .count();

        // ✅ Approved Students by Course
        Map<String, Long> approvedByCourse = students.stream()
            .filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus()))
            .collect(Collectors.groupingBy(Student::getCourse, Collectors.counting()));

        // ✅ Approved Students by Year
        Map<String, Long> approvedByYear = students.stream()
            .filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus()))
            .collect(Collectors.groupingBy(Student::getYear, Collectors.counting()));

        // ✅ Approved Students by Course + Year
        Map<String, Long> approvedByCourseAndYear = students.stream()
            .filter(s -> "APPROVED".equalsIgnoreCase(s.getStatus()))
            .collect(Collectors.groupingBy(
                s -> s.getCourse() + " - " + s.getYear() + " Year",
                Collectors.counting()
            ));

        // ✅ Prepare Course-Year Combined Lists
        List<String> comboLabels = new ArrayList<>(approvedByCourseAndYear.keySet());
        List<Long> comboData = new ArrayList<>(approvedByCourseAndYear.values());

        // 🔗 Add all to the model
        model.addAttribute("totalApplications", totalApplications);
        model.addAttribute("courseLabels", approvedByCourse.keySet());
        model.addAttribute("courseData", approvedByCourse.values());
        model.addAttribute("yearLabels", approvedByYear.keySet());
        model.addAttribute("yearData", approvedByYear.values());
        model.addAttribute("comboLabels", comboLabels);
        model.addAttribute("comboData", comboData);

        return "superadmin_statistics"; // your Thymeleaf file name
    }


    }





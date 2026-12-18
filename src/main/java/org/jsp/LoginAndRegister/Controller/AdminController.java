package org.jsp.LoginAndRegister.Controller;

import java.io.File;
import java.io.FileInputStream;
import java.util.List;
import java.util.stream.Collectors;

import org.jsp.LoginAndRegister.Entity.Student;
import org.jsp.LoginAndRegister.Repository.StudentRepository;
import org.jsp.LoginAndRegister.Utilities.CertificateGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.Optional;
import java.time.LocalDateTime;


@Controller
@RequestMapping("/admin")
public class AdminController {
	
	@Autowired
	private StudentRepository studentRepository;
	

//    @GetMapping("/login")
//    public String showLoginForm() {
//        return "admin_login";
//    }

//    @PostMapping("/login")
//    public String login(@RequestParam String username,
//                        @RequestParam String password,
//                        Model model) {
//        if ("admin".equals(username) && "admin123".equals(password)) {
//            return "redirect:/admin/dashboard";
//        } else {
//            model.addAttribute("error", "Invalid credentials!");
//            return "admin_login";
//        }
//    }

//    @GetMapping("/dashboard")
//    public String showDashboard() {
//        return "admin_dashboard";
//    }
    
    @GetMapping("/applications")
    public String viewApplications(Model model) {
    	List<Student> allStudents = studentRepository.findAll();

        // Only include students who have submitted the form with document
        List<Student> appliedStudents = allStudents.stream()
            .filter(student -> student.getDocumentPath() != null && !student.getDocumentPath().isEmpty())
            .collect(Collectors.toList());

        model.addAttribute("students", appliedStudents);
        return "application_list"; // Or your Thymeleaf template name
    }

//    @PostMapping("/applications/{id}/approve")
//    public String approveStudent(@PathVariable Long id) {
//        Student student = studentRepository.findById(id).orElse(null);
//        if (student != null) {
//            student.setStatus("APPROVED");
//            studentRepository.save(student);
//        }
//        return "redirect:/admin/applications";
//    }
//
//    @PostMapping("/applications/{id}/reject")
//    public String rejectStudent(@PathVariable Long id) {
//        Student student = studentRepository.findById(id).orElse(null);
//        if (student != null) {
//            student.setStatus("REJECTED");
//            studentRepository.save(student);
//        }
//        return "redirect:/admin/applications";
//    }
    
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
    
    @GetMapping("/dashboard")
    public String viewDashboard(Model model) {
        long totalApplications = studentRepository.countByDocumentPathIsNotNull(); // ✅ Real total applications
        long approved = studentRepository.countByStatus("APPROVED");
        long pending = studentRepository.countByStatusAndDocumentPathIsNotNull("PENDING"); // ✅ Only pending after submission
        long rejected = studentRepository.countByStatus("REJECTED");
        long reapplied = studentRepository.countByStatus("REAPPLIED");
        
        model.addAttribute("total", totalApplications); // ✅ updated
        model.addAttribute("approved", approved);
        model.addAttribute("pending", pending);
        model.addAttribute("rejected", rejected);
        model.addAttribute("reapplied", reapplied);
       

        return "admin_dashboard";
    }
    
    @PostMapping("/applications/{id}/approve")
    public String approveStudent(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Optional<Student> optionalStudent = studentRepository.findById(id);

        if (optionalStudent.isPresent()) {
            Student student = optionalStudent.get();

            if ("APPROVED".equals(student.getStatus())) {
                redirectAttributes.addFlashAttribute("message", "✅ Already approved.");
                return "redirect:/admin/applications";
            }

            student.setStatus("APPROVED");
            student.setApplyTimestamp(LocalDateTime.now());

            // Generate certificate
            try {
                String certNumber = "CERT/2025/" + student.getId(); // Use ID for unique cert
                student.setCertificateNumber(certNumber);

                CertificateGenerator.generateCertificate(
                    student.getFirstname() + " " + student.getLastname(),
                    student.getRollNo(),
                    student.getCourse(),
                    student.getPurpose(),
                    student.getYear(),
                    student.getId()
                );

            } catch (Exception e) {
                redirectAttributes.addFlashAttribute("error", "❌ Error generating certificate.");
                return "redirect:/admin/applications";
            }

            studentRepository.save(student);
            redirectAttributes.addFlashAttribute("success", "✅ Application approved and certificate generated.");
        } else {
            redirectAttributes.addFlashAttribute("error", "❌ Student not found.");
        }

        return "redirect:/admin/applications";
    }


    @PostMapping("/applications/{id}/reject")
    public String rejectStudent(
            @PathVariable Long id,
            @RequestParam("reason") String reason,
            RedirectAttributes redirectAttributes) {

        Student student = studentRepository.findById(id).orElse(null);

        if (student != null) {
            if ("APPROVED".equalsIgnoreCase(student.getStatus())) {
                redirectAttributes.addFlashAttribute("error", "✅ You cannot reject an already approved application for " + student.getFirstname());
            } else {
                student.setStatus("REJECTED");
                student.setRejectionReason(reason); // 🛠 Save rejection reason
                studentRepository.save(student);
                redirectAttributes.addFlashAttribute("warning", "⚠️ Application rejected for " + student.getFirstname());
            }
        } else {
            redirectAttributes.addFlashAttribute("error", "❌ Student not found.");
        }

        return "redirect:/admin/applications";
    }
}

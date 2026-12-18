package org.jsp.LoginAndRegister.Controller;

import org.jsp.LoginAndRegister.Entity.*;
import org.jsp.LoginAndRegister.Repository.StudentRepository;
import org.jsp.LoginAndRegister.Utilities.CertificateGenerator;
import org.jsp.LoginAndRegister.service.StudentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import java.io.File;
import java.io.FileInputStream;
import java.security.Principal;

import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class StudentController {

	@Value("${upload.dir}")
	private String uploadDir;

	@Autowired
	private StudentRepository studentRepository;

	@Autowired
	private StudentService studentService;

	@Autowired
	private JavaMailSender mailSender;
	private Boolean certificateDownloaded;

	@Autowired
	private HttpSession session;

	private BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	public StudentController(StudentService studentService) {
		super();
		this.studentService = studentService;
	}

	// handler method to handle list students and return mode and view
	@GetMapping("/students")
	public String listStudents(Model model) {
		model.addAttribute("students", studentService.getAllStudents());
		return "students";
	}

//	@GetMapping("/students/new")
//	public String createStudentForm(Model model) {
//		
//		// create student object to hold student form data
//		Student student = new Student();
//		model.addAttribute("student", student);
//		return "create_student";
//		
//	}

	@GetMapping("/student/signup")
	public String showSignupForm() {
		return "student_signup";
	}

	@PostMapping("/student/signup")
	public String processSignup(@RequestParam String firstname, @RequestParam String lastname,
			@RequestParam String email, @RequestParam String password, Model model) {
		email = email == null ? "" : email.trim().toLowerCase();
		if (studentRepository.findByEmail(email).isPresent()) {
			model.addAttribute("error", "Email already exists");
			return "student_signup";
		}

		Student student = new Student();
		student.setFirstname(firstname.trim());
		student.setLastname(lastname.trim());
		student.setEmail(email);
		student.setPassword(passwordEncoder.encode(password)); // Encrypt password
		student.setEnabled(true);
		student.setApprovalStatus(ApprovalStatus.PENDING);
		student.setStatus("NEW");

		studentRepository.save(student);
		model.addAttribute("name", student.getFirstname());
		return "signup_success"; // not redirect: this will show the success page
	}

	@GetMapping("/student/login")
	public String showLoginForm() {
		return "student_login";
	}

//	@PostMapping("/student/login")
//	public String processLogin(@RequestParam String email,
//	                           @RequestParam String password,
//	                           HttpSession session,
//	                           Model model) {
//	    Optional<Student> studentOpt = studentRepository.findByEmail(email);
//	    if (studentOpt.isPresent()) {
//	        Student student = studentOpt.get();
//	        if (passwordEncoder.matches(password, student.getPassword())) {
//	            session.setAttribute("loggedInStudent", student);
//	            return "redirect:/student/dashboard"; // student dashboard
//	        }
//	    }
//	    model.addAttribute("error", "Invalid email or password");
//	    return "student_login";
//	}

	@GetMapping("/student/dashboard")
	public String showDashboard(Model model) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		String email = authentication.getName(); // gets logged-in user's email

		Optional<Student> optionalStudent = studentRepository.findByEmail(email);
		if (optionalStudent.isEmpty()) {
			return "redirect:/student/login";
		}

		Student student = optionalStudent.get();
		boolean accountApproved = student.getApprovalStatus() == ApprovalStatus.APPROVED;
		model.addAttribute("student", student);
		model.addAttribute("accountApproved", accountApproved);
		return "student_dashboard";
	}
	public String studentDashboard(Model model, Principal principal) {
	    String email = principal.getName();
	    Student student = studentRepository.findByEmail(email).orElse(null);
	    model.addAttribute("student", student);
	    return "student/dashboard";
	}

	@GetMapping("/student/apply")
	public String showApplicationForm(Model model, RedirectAttributes redirectAttributes) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		String email = authentication.getName(); // logged-in email

		Optional<Student> optionalStudent = studentRepository.findByEmail(email);
		if (optionalStudent.isPresent()) {
			Student student = optionalStudent.get();
			if (!student.isEnabled() || student.getApprovalStatus() != ApprovalStatus.APPROVED) {
				redirectAttributes.addFlashAttribute("message", "Your account is waiting for super-admin approval. You cannot apply yet.");
				return "redirect:/student/dashboard";
			}
			model.addAttribute("student", student);
			return "apply_certificate"; // ✅ Go to form page
		}

		return "redirect:/student/login"; // fallback
	}
	
	@PostMapping("/student/apply")
	public String submitApplication(
	        @RequestParam("rollNo") String rollNo,
	        @RequestParam("course") String course,
	        @RequestParam("year") String year,
	        @RequestParam("purpose") String purpose,
	        @RequestParam("document") MultipartFile document,
	        RedirectAttributes redirectAttributes) throws IOException {

	    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
	    String email = authentication.getName();

	    Optional<Student> optionalStudent = studentRepository.findByEmail(email);
	    if (optionalStudent.isEmpty()) {
	        return "redirect:/student/login";
	    }

	    Student student = optionalStudent.get();

	    if (!student.isEnabled() || student.getApprovalStatus() != ApprovalStatus.APPROVED) {
	        redirectAttributes.addFlashAttribute("message", "Your account must be approved by the super admin before you can apply.");
	        return "redirect:/student/dashboard";
	    }

	    // Prevent reapplication within 30 days (for APPROVED status)
	    if ("APPROVED".equals(student.getStatus())) {
	        if (student.getApplyTimestamp() != null) {
	            Duration diff = Duration.between(student.getApplyTimestamp(), LocalDateTime.now());
	            if (diff.toDays() < 30) {
	                redirectAttributes.addFlashAttribute("message", "⏳ You can reapply only after 30 days from your last approval.");
	                return "redirect:/student/dashboard";
	            }
	        }
	    }

	    // For REJECTED applications: optional short wait logic can be added here

	    // Set updated student info
	    student.setRollNo(rollNo);
	    student.setCourse(course);
	    student.setYear(year);
	    student.setPurpose(purpose);

	    // Handle uploaded document
	    if (!document.isEmpty()) {
	        if (!document.getContentType().equals("application/pdf")) {
	            redirectAttributes.addFlashAttribute("message", "❗ Only PDF files are allowed.");
	            return "redirect:/student/apply";
	        }

	        String fileName = UUID.randomUUID() + "_" + document.getOriginalFilename();
	        Path filePath = Paths.get(uploadDir, fileName);
	        Files.createDirectories(filePath.getParent());
	        Files.copy(document.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

	        student.setDocumentPath(fileName);
	    }

	    // Update application status and timestamp
	    student.setStatus("PENDING");
	    student.setApplyTimestamp(LocalDateTime.now());
	    student.setRejectionReason(null);
	    studentRepository.save(student);

	    redirectAttributes.addFlashAttribute("message", "🎉 Application submitted successfully!");
	    return "redirect:/student/dashboard";
	}


//	@PostMapping("/students")
//	public String saveStudent(@RequestParam("firstname") String firstname,
//	                          @RequestParam("lastname") String lastname,
//	                          @RequestParam("email") String email,
//	                          @RequestParam("age") Integer age,
//	                          @RequestParam("collage") String collage,
//	                          @RequestParam("documentPath") MultipartFile file) {
//	    Student student = new Student();
//	    student.setFirstname(firstname);
//	    student.setLastname(lastname);
//	    student.setEmail(email);
//	    
//	    	    
//
//	    try {
//	        if (!file.isEmpty()) {
//	            String uploadDir = "uploads/";
//	            String fileName = file.getOriginalFilename();
//	            Path uploadPath = Paths.get(uploadDir);
//	            if (!Files.exists(uploadPath)) {
//	                Files.createDirectories(uploadPath);
//	            }
//	            Path filePath = uploadPath.resolve(fileName);
//	            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
//	            student.setDocumentPath(fileName); // Save file name
//	        }
//
//	        student.setStatus("PENDING"); // Default status
//	        studentRepository.save(student);
//	    } catch (IOException e) {
//	        e.printStackTrace();
//	    }
//
//	    return "redirect:/students";
//	}

	@GetMapping("/students/edit/{id}")
	public String editStudentForm(@PathVariable Long id, Model model) {
		model.addAttribute("student", studentService.getStudentById(id));
		return "edit_student";
	}

	@PostMapping("/students/{id}")
	public String updateStudent(@PathVariable Long id, @ModelAttribute("student") Student student, Model model) {

		// get student from database by id
		Student existingStudent = studentService.getStudentById(id);
		existingStudent.setId(id);
		existingStudent.setFirstname(student.getFirstname());
		existingStudent.setLastname(student.getLastname());
		existingStudent.setEmail(student.getEmail());

		// save updated student object
		studentService.updateStudent(existingStudent);
		return "redirect:/students";
	}

	// handler method to handle delete student request

	@GetMapping("/students/{id}")
	public String deleteStudent(@PathVariable Long id) {
		studentService.deleteStudentById(id);
		return "redirect:/students";
	}
	
	@GetMapping("/student/generate-certificate")
	public ResponseEntity<Resource> downloadOwnCertificate(Principal principal) throws Exception {
		Student student = studentRepository.findByEmail(principal.getName()).orElse(null);
	    
	    if (student != null && "APPROVED".equals(student.getStatus())) {
	        String path = CertificateGenerator.generateCertificate(
	            student.getFirstname() + " " + student.getLastname(),
	            student.getRollNo(),
	            student.getCourse(),
	            student.getPurpose(),
	            student.getYear(),
	            student.getId()
	        );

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
	

	// ------otp section ------//

	// Step 1: Send OTP to Email
	@PostMapping("/student/send-otp")
	public String sendOtp(@RequestParam String email, Model model) {
		Optional<Student> studentOpt = studentRepository.findByEmail(email);
		if (studentOpt.isEmpty()) {
			model.addAttribute("error", "Email not registered");
			return "student_login";
		}

		Long lastSent = (Long) session.getAttribute("otpSentAt");
		long now = System.currentTimeMillis();
		if (lastSent != null && now - lastSent < 60_000) {
			model.addAttribute("error", "Please wait one minute before requesting another OTP");
			model.addAttribute("email", email);
			return "verify_otp";
		}

		String otp = String.valueOf((int) (Math.random() * 9000) + 1000); // 4-digit OTP
		session.setAttribute("otp", otp);
		session.setAttribute("email", email);
		session.setAttribute("otpSentAt", now);
		session.setAttribute("otpAttempts", 0);

		// Send Email
		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(email);
		message.setSubject("OTP for Login - Cyber Web Technologies");
		message.setText("Your OTP is: " + otp);
		mailSender.send(message);

		model.addAttribute("email", email);
		return "verify_otp"; // Create a form page to verify OTP
	}

	// Step 2: Verify OTP
	@PostMapping({"/student/verify-otp", "/verify-otp"})
	public String verifyOtp(@RequestParam String otp, Model model) {
		String sessionOtp = (String) session.getAttribute("otp");
		String email = (String) session.getAttribute("email");
		Long sentAt = (Long) session.getAttribute("otpSentAt");
		Integer attempts = (Integer) session.getAttribute("otpAttempts");
		if (attempts == null) attempts = 0;

		if (sentAt == null || System.currentTimeMillis() - sentAt > 300_000) {
			session.removeAttribute("otp");
			model.addAttribute("error", "OTP has expired. Please request a new one.");
			model.addAttribute("email", email);
			return "verify_otp";
		}
		if (attempts >= 5) {
			model.addAttribute("error", "Too many incorrect attempts. Please request a new OTP.");
			model.addAttribute("email", email);
			return "verify_otp";
		}

		session.setAttribute("otpAttempts", attempts + 1);
		if (sessionOtp != null && otp != null && otp.trim().equals(sessionOtp)) {
			Optional<Student> studentOpt = studentRepository.findByEmail(email);
			if (studentOpt.isPresent()) {
				Student student = studentOpt.get();
				session.setAttribute("loggedInStudent", student);
				return "redirect:/student/dashboard";
			} else {
				model.addAttribute("error", "Student not found");
				return "student_login";
			}
		}

	model.addAttribute("error", "Invalid OTP (" + (attempts + 1) + " of 5 attempts)");
		model.addAttribute("email", email);
		return "verify_otp";
	}
	@GetMapping("/student/reapply")
	public String showReapplyForm(@RequestParam(value = "email", required = false) String email, Model model) {
	    if (email == null) {
	        return "redirect:/student/dashboard"; // or error page
	    }

	    Student student = studentRepository.findByEmail(email).orElse(null);
	    if (student != null && student.isEnabled()
	            && student.getApprovalStatus() == ApprovalStatus.APPROVED
	            && "REJECTED".equalsIgnoreCase(student.getStatus())) {
	        model.addAttribute("student", student);
	        return "student/reapply-form";
	    }
	    return "redirect:/student/dashboard";
	}

	


@PostMapping("/student/reapply")
public String handleReapply(@ModelAttribute Student updatedStudent,
                            @RequestParam("document") MultipartFile document,
                            RedirectAttributes redirectAttributes) {
    Student existing = studentRepository.findByEmail(updatedStudent.getEmail()).orElse(null);

    if (existing != null && existing.isEnabled()
            && existing.getApprovalStatus() == ApprovalStatus.APPROVED
            && "REJECTED".equalsIgnoreCase(existing.getStatus())) {
        try {
            if (!document.isEmpty()) {
                String fileName = System.currentTimeMillis() + "_" + document.getOriginalFilename();
                Path path = Paths.get(uploadDir, fileName);
                Files.createDirectories(path.getParent());
                Files.write(path, document.getBytes());
                existing.setDocumentPath(fileName);
            }

            existing.setFirstname(updatedStudent.getFirstname());
            existing.setLastname(updatedStudent.getLastname());
            existing.setCourse(updatedStudent.getCourse());
            existing.setRollNo(updatedStudent.getRollNo());
            existing.setStatus("REAPPLIED");

            studentRepository.save(existing);
            redirectAttributes.addFlashAttribute("success", "✅ Reapplied successfully!");
        } catch (IOException e) {
            redirectAttributes.addFlashAttribute("error", "❌ File upload failed.");
        }
    } else {
        redirectAttributes.addFlashAttribute("error", "❌ Not eligible to reapply.");
    }

    return "redirect:/student/dashboard";




}
}

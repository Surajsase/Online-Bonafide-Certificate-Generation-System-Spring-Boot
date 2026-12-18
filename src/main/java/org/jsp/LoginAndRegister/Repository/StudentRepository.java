package org.jsp.LoginAndRegister.Repository;
import java.util.List;
import java.util.Optional;

import org.jsp.LoginAndRegister.Entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {

	 long countByStatus(String status);
	 Optional<Student> findByEmail(String email);
	 List<Student> findByDocumentPathIsNotNull();
	 Optional<Student> findByEmailAndOtp(String email, String otp);
	 long countByStatusAndDocumentPathIsNotNull(String status);
//	 long countByStatusAndCertificatePathIsNotNull(String status);
	 long countByDocumentPathIsNotNull();
	 List<Student> findByStatus(String status);
	 List<Student> findByApprovalStatus(ApprovalStatus approvalStatus);


}

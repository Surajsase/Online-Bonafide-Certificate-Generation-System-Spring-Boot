package org.jsp.LoginAndRegister.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.jsp.LoginAndRegister.Entity.BonafideApplication;

public interface ApplicationRepository extends JpaRepository<BonafideApplication, Long> {
    // Custom queries if needed
	
}



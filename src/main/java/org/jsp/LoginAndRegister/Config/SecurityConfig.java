package org.jsp.LoginAndRegister.Config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf().disable()
            .authorizeHttpRequests(auth -> auth
            	    .requestMatchers("/css/**", "/js/**", "/images/**", "/", "/student/signup", "/student/login", "/student/forgot-password").permitAll()
            	    .requestMatchers("/admin/**").hasRole("ADMIN")
            	    .requestMatchers("/super-admin/**").hasRole("SUPER_ADMIN")
            	    .requestMatchers("/student/**").hasRole("STUDENT")
            	    .anyRequest().authenticated()
            )
            .formLogin(form -> form
            	    .loginPage("/student/login")
            	    .loginProcessingUrl("/student/login")
            	    .usernameParameter("email")
            	    .passwordParameter("password")
            	    .successHandler(customSuccessHandler()) // Use custom handler
            	    .failureUrl("/student/login?error=true")
            	    .permitAll()
            )
            .sessionManagement(session -> session
            	    .invalidSessionUrl("/student/login?session=invalid")
            	    .maximumSessions(1)
            	    .expiredUrl("/student/login?session=expired")
            )
            .logout(logout -> logout
            	    .logoutUrl("/logout")
            	    .logoutSuccessUrl("/student/login?logout=true")
            	    .invalidateHttpSession(true)
            	    .deleteCookies("JSESSIONID")
            );

        return http.build();
    }
    
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    @Bean
    public AuthenticationSuccessHandler customSuccessHandler() {
        return (request, response, authentication) -> {
            boolean isSuperAdmin = authentication.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_SUPER_ADMIN"));
            if (isSuperAdmin) {
                response.sendRedirect("/super-admin/dashboard");
                return;
            }

            boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_ADMIN"));
            if (isAdmin) {
                response.sendRedirect("/admin/dashboard");
            } else {
                response.sendRedirect("/student/dashboard");
            }
        };
    }
}
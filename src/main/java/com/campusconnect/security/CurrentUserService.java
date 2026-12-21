package com.campusconnect.security;

import com.campusconnect.domain.Student;
import com.campusconnect.exception.UnauthorizedException;
import com.campusconnect.repository.StudentRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Resolves the authenticated student for the current request.
 */
@Service
public class CurrentUserService {

    private final StudentRepository studentRepository;

    public CurrentUserService(StudentRepository studentRepository) {
        this.studentRepository = studentRepository;
    }

    public Student requireCurrentStudent() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new UnauthorizedException("Authentication is required");
        }
        Object principal = authentication.getPrincipal();
        if (!(principal instanceof Student principalStudent)) {
            throw new UnauthorizedException("Authentication is required");
        }
        Integer id = principalStudent.getId();
        if (id == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        // Reload so profile updates and account deletion take effect immediately.
        return studentRepository.findById(id)
                .orElseThrow(() -> new UnauthorizedException("Account no longer exists"));
    }
}

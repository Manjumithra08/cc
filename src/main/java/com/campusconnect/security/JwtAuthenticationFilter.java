package com.campusconnect.security;

import com.campusconnect.config.AdminProperties;
import com.campusconnect.domain.Role;
import com.campusconnect.domain.Student;
import com.campusconnect.repository.StudentRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Reads the Bearer token, loads the student by college_email and authenticates the request
 * with the student entity as principal and ROLE_&lt;role&gt; as authority. The role is derived from
 * the configured ADMIN_COLLEGE_EMAILS list, never from a database column.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final StudentRepository studentRepository;
    private final AdminProperties adminProperties;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   StudentRepository studentRepository,
                                   AdminProperties adminProperties) {
        this.jwtService = jwtService;
        this.studentRepository = studentRepository;
        this.adminProperties = adminProperties;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7).trim();
            jwtService.parseToken(token).ifPresent(payload -> {
                studentRepository.findByCollegeEmailIgnoreCase(payload.collegeEmail()).ifPresent(student -> {
                    Role role = adminProperties.roleFor(student.getCollegeEmail());
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            student,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                });
            });
        }
        filterChain.doFilter(request, response);
    }
}

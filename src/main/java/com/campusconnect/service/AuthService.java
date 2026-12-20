package com.campusconnect.service;

import com.campusconnect.domain.Role;
import com.campusconnect.domain.Student;
import com.campusconnect.dto.AuthResponse;
import com.campusconnect.dto.DtoMapper;
import com.campusconnect.dto.LoginRequest;
import com.campusconnect.dto.RegisterRequest;
import com.campusconnect.dto.StudentResponse;
import com.campusconnect.exception.DuplicateResourceException;
import com.campusconnect.exception.UnauthorizedException;
import com.campusconnect.repository.StudentRepository;
import com.campusconnect.security.CurrentUserService;
import com.campusconnect.security.JwtService;
import com.campusconnect.config.JwtProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final CurrentUserService currentUserService;

    public AuthService(StudentRepository studentRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       JwtProperties jwtProperties,
                       CurrentUserService currentUserService) {
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (studentRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with email '" + email + "' already exists");
        }
        Student student = new Student();
        student.setName(request.name().trim());
        student.setEmail(email);
        student.setPassword(passwordEncoder.encode(request.password()));
        student.setRole(Role.STUDENT);
        Student saved = studentRepository.save(student);
        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Student student = studentRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        String stored = student.getPassword();
        if (stored == null || !passwordEncoder.matches(request.password(), stored)) {
            throw new UnauthorizedException("Invalid email or password");
        }
        return buildAuthResponse(student);
    }

    @Transactional(readOnly = true)
    public StudentResponse currentStudent() {
        return DtoMapper.toStudent(currentUserService.requireCurrentStudent());
    }

    private AuthResponse buildAuthResponse(Student student) {
        String token = jwtService.generateToken(student);
        return new AuthResponse(token, "Bearer", jwtProperties.expirationMinutes(), DtoMapper.toStudent(student));
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}

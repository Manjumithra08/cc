package com.campusconnect.service;

import com.campusconnect.config.AdminProperties;
import com.campusconnect.config.JwtProperties;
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
    private final AdminProperties adminProperties;

    public AuthService(StudentRepository studentRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       JwtProperties jwtProperties,
                       CurrentUserService currentUserService,
                       AdminProperties adminProperties) {
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.currentUserService = currentUserService;
        this.adminProperties = adminProperties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String collegeEmail = normalizeEmail(request.collegeEmail());
        String rollNumber = request.rollNumber().trim();
        if (studentRepository.existsByCollegeEmailIgnoreCase(collegeEmail)) {
            throw new DuplicateResourceException("An account with college email '" + collegeEmail + "' already exists");
        }
        if (studentRepository.existsByRollNumberIgnoreCase(rollNumber)) {
            throw new DuplicateResourceException("An account with roll number '" + rollNumber + "' already exists");
        }
        Student student = new Student();
        student.setFullName(request.fullName().trim());
        student.setCollegeEmail(collegeEmail);
        student.setRollNumber(rollNumber);
        student.setCollegeName(request.collegeName().trim());
        student.setPasswordHash(passwordEncoder.encode(request.password()));
        Student saved = studentRepository.save(student);
        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Student student = studentRepository.findByCollegeEmailIgnoreCase(normalizeEmail(request.collegeEmail()))
                .orElseThrow(() -> new UnauthorizedException("Invalid college email or password"));
        String storedHash = student.getPasswordHash();
        if (storedHash == null || !passwordEncoder.matches(request.password(), storedHash)) {
            throw new UnauthorizedException("Invalid college email or password");
        }
        return buildAuthResponse(student);
    }

    @Transactional(readOnly = true)
    public StudentResponse currentStudent() {
        Student student = currentUserService.requireCurrentStudent();
        return DtoMapper.toStudent(student, adminProperties.roleFor(student.getCollegeEmail()));
    }

    private AuthResponse buildAuthResponse(Student student) {
        Role role = adminProperties.roleFor(student.getCollegeEmail());
        String token = jwtService.generateToken(student, role);
        return new AuthResponse(token, "Bearer", jwtProperties.expirationMinutes(), DtoMapper.toStudent(student, role));
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}

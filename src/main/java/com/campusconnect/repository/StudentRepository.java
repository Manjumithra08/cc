package com.campusconnect.repository;

import com.campusconnect.domain.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Integer> {

    Optional<Student> findByCollegeEmailIgnoreCase(String collegeEmail);

    boolean existsByCollegeEmailIgnoreCase(String collegeEmail);

    boolean existsByRollNumberIgnoreCase(String rollNumber);
}

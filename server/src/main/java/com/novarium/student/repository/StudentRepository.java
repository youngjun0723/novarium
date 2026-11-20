package com.novarium.student.repository;

import com.novarium.student.domain.Student;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepository extends JpaRepository<Student, Long> {

  boolean existsByAccountId(Long accountId);

  Optional<Student> findByAccountId(Long accountId);
}

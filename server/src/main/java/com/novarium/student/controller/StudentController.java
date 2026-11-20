package com.novarium.student.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.student.dto.CreateStudentRequest;
import com.novarium.student.dto.StudentResponse;
import com.novarium.student.service.StudentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/students")
public class StudentController {

  private final StudentService studentService;

  public StudentController(StudentService studentService) {
    this.studentService = studentService;
  }

  @PostMapping
  public ResponseEntity<StudentResponse> create(
      @CurrentAccountId Long accountId, @Valid @RequestBody CreateStudentRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(studentService.create(accountId, request));
  }

  @GetMapping("/me")
  public StudentResponse me(@CurrentAccountId Long accountId) {
    return studentService.getMine(accountId);
  }
}

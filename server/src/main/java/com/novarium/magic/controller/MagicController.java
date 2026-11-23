package com.novarium.magic.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.magic.dto.MagicDtos.LessonResultRequest;
import com.novarium.magic.dto.MagicDtos.LessonResultResponse;
import com.novarium.magic.dto.MagicDtos.LessonStartResponse;
import com.novarium.magic.dto.MagicDtos.SpellResponse;
import com.novarium.magic.dto.MagicDtos.StartLessonRequest;
import com.novarium.magic.service.MagicService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MagicController {

  private final MagicService magicService;

  public MagicController(MagicService magicService) {
    this.magicService = magicService;
  }

  @GetMapping("/magic/spells")
  public List<SpellResponse> spells(@CurrentAccountId Long accountId) {
    return magicService.spells(accountId);
  }

  @PostMapping("/lessons")
  @ResponseStatus(HttpStatus.CREATED)
  public LessonStartResponse start(
      @CurrentAccountId Long accountId, @Valid @RequestBody StartLessonRequest request) {
    return magicService.startLesson(accountId, request.spellCode());
  }

  @PostMapping("/lessons/{lessonId}/result")
  public LessonResultResponse submit(
      @CurrentAccountId Long accountId,
      @PathVariable Long lessonId,
      @Valid @RequestBody LessonResultRequest request) {
    return magicService.submit(accountId, lessonId, request.accuracy());
  }
}

package com.novarium.greenhouse.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.greenhouse.dto.RestDtos.RestInfo;
import com.novarium.greenhouse.dto.RestDtos.RestResponse;
import com.novarium.greenhouse.service.RestService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/students/me/rest")
public class GreenhouseController {

  private final RestService restService;

  public GreenhouseController(RestService restService) {
    this.restService = restService;
  }

  /** 오늘 남은 휴식 횟수와 기력 비용 */
  @GetMapping
  public RestInfo info(@CurrentAccountId Long accountId) {
    return restService.info(accountId);
  }

  @PostMapping
  public RestResponse rest(@CurrentAccountId Long accountId) {
    return restService.rest(accountId);
  }
}

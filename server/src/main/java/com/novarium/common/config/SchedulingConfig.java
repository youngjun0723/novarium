package com.novarium.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 주기 작업(@Scheduled) 켜기. 게임 규칙은 스케줄러 없이 접속 시 계산하고(PROGRESS 결정 2026-11-20), 여기는 데이터 정리 같은 운영 작업만 둔다 —
 * 지금은 만료 리프레시 토큰 정리(M9-2) 하나.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {}

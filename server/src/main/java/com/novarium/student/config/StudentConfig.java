package com.novarium.student.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({StudentBalance.class, GrowthBalance.class})
public class StudentConfig {}

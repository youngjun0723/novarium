package com.novarium.greenhouse.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RestBalance.class)
public class GreenhouseConfig {}

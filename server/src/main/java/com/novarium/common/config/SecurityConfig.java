package com.novarium.common.config;

import com.novarium.common.exception.ErrorCode;
import jakarta.servlet.DispatcherType;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 무상태(JWT) API 서버용 보안 설정. 헬스 체크·API 문서·인증 API만 공개하고 나머지는 모두 Bearer access 토큰을 요구한다. 토큰 검증은 Spring
 * Security OAuth2 Resource Server + auth.config.JwtConfig의 JwtDecoder가 맡는다.
 */
@Configuration
public class SecurityConfig {

  private static final String AUTH_API = "/api/v1/auth/";

  private static final String[] PUBLIC_PATHS = {
    "/actuator/health", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"
  };

  private static final String UNAUTHORIZED_BODY =
      "{\"code\":\"%s\",\"message\":\"%s\",\"details\":{}}"
          .formatted(ErrorCode.UNAUTHORIZED.name(), ErrorCode.UNAUTHORIZED.message());

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    AuthenticationEntryPoint unauthorized = unauthorizedEntryPoint();
    return http.csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth ->
            auth
                // 컨트롤러 밖 오류가 /error로 넘어갈 때 원래 상태 코드 대신 401이 나가지 않게
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .requestMatchers(PUBLIC_PATHS)
                .permitAll()
                .requestMatchers(AUTH_API + "**")
                .permitAll()
                .anyRequest()
                .authenticated())
        .oauth2ResourceServer(oauth ->
            oauth
                .bearerTokenResolver(ignoreBearerOnAuthApi())
                .jwt(Customizer.withDefaults())
                .authenticationEntryPoint(unauthorized))
        .exceptionHandling(e -> e.authenticationEntryPoint(unauthorized))
        .build();
  }

  /** 비밀번호는 BCrypt 해시로만 저장한다 (느린 해시라 무차별 대입에 강함) */
  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  /**
   * 인증 API에서는 Authorization 헤더를 읽지 않는다. 클라이언트가 만료된 access 토큰을 붙인 채 /auth/refresh를 불러도 JWT 검증 필터가
   * 401로 막지 않게 하기 위해서다.
   */
  private static BearerTokenResolver ignoreBearerOnAuthApi() {
    DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
    return request ->
        request.getRequestURI().startsWith(AUTH_API) ? null : delegate.resolve(request);
  }

  /** 인증 실패도 다른 에러와 같은 { code, message, details } 형식으로 응답한다 */
  private static AuthenticationEntryPoint unauthorizedEntryPoint() {
    return (request, response, exception) -> {
      response.setStatus(ErrorCode.UNAUTHORIZED.status().value());
      response.setHeader("WWW-Authenticate", "Bearer");
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.setCharacterEncoding(StandardCharsets.UTF_8.name());
      response.getWriter().write(UNAUTHORIZED_BODY);
    };
  }
}

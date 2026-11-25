package com.novarium.auth.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 로그인·가입 횟수 제한 (novarium.auth.limit.*, docs/04 §7). 게임 밸런스가 아니라 보안 설정이라 application.yml에 둔다. 잘못된
 * 값이면 서버 시작 때 실패한다.
 *
 * @param loginMaxFailures 같은 (IP, 이메일)로 창 안에 이만큼 틀리면 막는다
 * @param ipMaxFailures 한 IP가 여러 계정을 합쳐 창 안에 이만큼 틀리면 그 IP를 막는다 (계정 바꿔 가며 찌르기)
 * @param loginWindow 실패를 세는 창
 * @param signupMaxPerIp 한 IP가 창 안에 가입을 시도할 수 있는 횟수
 * @param signupWindow 가입을 세는 창
 */
@ConfigurationProperties("novarium.auth.limit")
public record AuthLimitProperties(
    int loginMaxFailures,
    int ipMaxFailures,
    Duration loginWindow,
    int signupMaxPerIp,
    Duration signupWindow) {

  public AuthLimitProperties {
    if (loginMaxFailures < 1 || ipMaxFailures < loginMaxFailures || signupMaxPerIp < 1) {
      throw new IllegalStateException(
          "novarium.auth.limit: 한도는 1 이상, ip-max-failures ≥ login-max-failures");
    }
    if (loginWindow == null || loginWindow.isNegative() || loginWindow.isZero()) {
      throw new IllegalStateException("novarium.auth.limit.login-window는 0보다 커야 합니다");
    }
    if (signupWindow == null || signupWindow.isNegative() || signupWindow.isZero()) {
      throw new IllegalStateException("novarium.auth.limit.signup-window는 0보다 커야 합니다");
    }
  }
}

package com.novarium.auth.service;

import com.novarium.auth.config.AuthLimitProperties;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 로그인·가입 횟수 제한 (docs/04 §7, M8-2): 비밀번호 무차별 대입·계정 대량 생성을 늦춘다. 창(window) 단위로 센다 — 창이 시작된 뒤 정해진 시간 안의
 * 횟수가 한도에 닿으면 창이 끝날 때까지 429 TOO_MANY_ATTEMPTS(details.retryAfterSeconds).
 *
 * <ul>
 *   <li>로그인 실패는 <b>(IP, 이메일) 쌍</b>으로 센다. 이메일만으로 세면 공격자가 남의 계정을 일부러 틀려서 잠글 수 있다(계정 잠금 DoS).
 *   <li>한 IP가 계정을 바꿔 가며 틀리는 것(크리덴셜 스터핑)은 IP 전체 실패 수로 따로 막는다.
 *   <li>있는 계정·없는 계정을 똑같이 센다 — 응답으로 가입 여부를 알 수 없게(M2-1과 같은 원칙).
 * </ul>
 *
 * <p>한계: 기록이 이 서버의 메모리에 있다. 서버가 여러 대면 대마다 따로 세고 재시작하면 사라진다 → 그때는 Redis 같은 공용 저장소(INCR + EXPIRE)로
 * 옮긴다. 확인과 기록 사이에 동시 요청이 몇 개 더 들어올 수 있지만, 정확한 계량이 아니라 속도를 늦추는 것이 목적이라 받아들인다. IP는 요청의 원격 주소다 — 리버스
 * 프록시 뒤에서는 프록시 설정(server.forward-headers-strategy)을 함께 맞춘다.
 */
@Component
public class AuthRateLimiter {

  /** 기록이 이만큼 쌓이면 새로 기록할 때 끝난 창을 치운다 (주소를 바꿔 가며 보내도 메모리가 끝없이 늘지 않게) */
  static final int PRUNE_THRESHOLD = 10_000;

  private record Window(Instant start, int count) {}

  private final Map<String, Window> windows = new ConcurrentHashMap<>();
  private final AuthLimitProperties limits;
  private final Clock clock;

  public AuthRateLimiter(AuthLimitProperties limits, Clock clock) {
    this.limits = limits;
    this.clock = clock;
  }

  /** 로그인 전에: 이 IP나 이 (IP, 이메일)이 막혀 있으면 BCrypt 비교도 하지 않고 거절 */
  public void checkLogin(String ip, String email) {
    Instant now = clock.instant();
    blockIfFull(ipKey(ip), limits.ipMaxFailures(), now);
    blockIfFull(pairKey(ip, email), limits.loginMaxFailures(), now);
  }

  public void loginFailed(String ip, String email) {
    Instant now = clock.instant();
    add(ipKey(ip), now);
    add(pairKey(ip, email), now);
  }

  /** 맞게 로그인했으면 그 쌍의 실패는 지운다 (IP 전체 실패는 남긴다 — 한 계정만 맞혀 가며 나머지를 찌르지 못하게) */
  public void loginSucceeded(String ip, String email) {
    windows.remove(pairKey(ip, email));
  }

  /** 가입 시도마다 센다 (성공·실패 무관) */
  public void checkSignup(String ip) {
    Instant now = clock.instant();
    String key = "signup:" + ip;
    blockIfFull(key, limits.signupMaxPerIp(), now);
    add(key, now);
  }

  /** 끝난 창을 모두 치운다 */
  public void prune() {
    Instant now = clock.instant();
    windows.entrySet().removeIf(e -> !now.isBefore(end(e.getKey(), e.getValue())));
  }

  int trackedKeys() {
    return windows.size();
  }

  private void blockIfFull(String key, int max, Instant now) {
    Window w = windows.get(key);
    if (w == null) return;
    Instant end = end(key, w);
    if (!now.isBefore(end) || w.count() < max) return;
    long retryAfter = Math.max(1L, Duration.between(now, end).toSeconds());
    throw new BusinessException(
        ErrorCode.TOO_MANY_ATTEMPTS, Map.of("retryAfterSeconds", retryAfter));
  }

  private void add(String key, Instant now) {
    windows.compute(
        key,
        (k, w) ->
            w == null || !now.isBefore(end(k, w))
                ? new Window(now, 1)
                : new Window(w.start(), w.count() + 1));
    if (windows.size() > PRUNE_THRESHOLD) prune();
  }

  private Instant end(String key, Window w) {
    Duration window = key.startsWith("signup:") ? limits.signupWindow() : limits.loginWindow();
    return w.start().plus(window);
  }

  private static String ipKey(String ip) {
    return "ip:" + ip;
  }

  /** 이메일은 AuthService와 같게 정규화 (대소문자·앞뒤 공백을 바꿔 한도를 피하지 못하게) */
  private static String pairKey(String ip, String email) {
    return "login:" + ip + "|" + email.trim().toLowerCase(Locale.ROOT);
  }
}

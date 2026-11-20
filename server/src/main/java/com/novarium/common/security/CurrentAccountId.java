package com.novarium.common.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 붙이면 access 토큰의 sub(계정 id)가 Long으로 들어온다. 요청 본문이나 경로로 계정 id를 받지 않으므로 남의 계정으로 위장할 수 없다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentAccountId {}

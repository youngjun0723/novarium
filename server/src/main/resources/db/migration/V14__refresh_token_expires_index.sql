-- M9-2 만료 토큰 정리: "expires_at <= 지금"인 행을 나눠 지울 때 전체를 훑지 않도록
CREATE INDEX idx_refresh_token_expires ON refresh_token (expires_at);

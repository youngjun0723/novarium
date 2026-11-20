/** 게임 내부 해상도. 모든 씬은 이 크기 기준으로 그리고, 화면에는 정수배로 확대한다. */
export const GAME_WIDTH = 320;
export const GAME_HEIGHT = 180;

/** 창 크기에 들어가는 가장 큰 정수 배율 (최소 1). 소수 배율이면 픽셀이 뭉개진다. */
export function integerZoom(viewWidth: number, viewHeight: number): number {
  return Math.max(1, Math.floor(Math.min(viewWidth / GAME_WIDTH, viewHeight / GAME_HEIGHT)));
}

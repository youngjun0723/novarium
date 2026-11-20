// 씬에서 쓸 pixelfx 이펙트 모듈 모음. 씬은 pixelfx를 직접 import하지 않고 여기서 가져간다.
// M1-2에서 마법 6종 프리셋(presets.ts)으로 확장한다.
import * as frostNova from 'pixelfx/fx/ice/frost-nova';

export const EFFECTS = { frostNova } as const;

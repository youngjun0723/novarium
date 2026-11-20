// 장소 분위기 이펙트 (docs/06-이펙트매핑.md §2). 맵 데이터는 이름(AmbientKey)만 알고, pixelfx 모듈은 여기서만 고른다.
import type { FxModule } from 'pixelfx';
import * as iris from 'pixelfx/fx/transitions/iris';
import * as aurora from 'pixelfx/fx/weather/aurora';
import * as blizzard from 'pixelfx/fx/weather/blizzard';
import * as brazier from 'pixelfx/fx/fire/brazier';
import * as torch from 'pixelfx/fx/fire/torch';
import type { AmbientKey } from '../data/maps';

export const AMBIENT: Readonly<Record<AmbientKey, FxModule>> = { torch, brazier, blizzard, aurora };

/** 장소 이동 전환. iris는 0.99~1.2초에 완전히 닫혀 있으므로 그 사이에 맵을 바꾼다 */
export const TRANSITION = { effect: iris as FxModule, shutAt: 1.05 } as const;

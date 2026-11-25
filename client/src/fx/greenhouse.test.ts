import { describe, expect, it } from 'vitest';
import { GREENHOUSE_FX } from './greenhouse';

describe('GREENHOUSE_FX', () => {
  const entries = Object.entries(GREENHOUSE_FX);

  it.each(entries)('%s: id가 pixelfx 카탈로그의 실제 이펙트와 일치한다', async (_name, preset) => {
    const mod = (await import(`pixelfx/fx/${preset.id}`)) as { meta: unknown };
    expect(mod.meta).toBe(preset.effect.meta);
  });

  it('분수·졸음은 루프(직접 멈춘다), 회복 고리는 한 번 (docs/06 §2)', () => {
    expect(GREENHOUSE_FX.fountain.effect.meta.loop).toBe(true);
    expect(GREENHOUSE_FX.doze.effect.meta.loop).toBe(true);
    expect(GREENHOUSE_FX.healRing.effect.meta.loop).toBe(false);
  });
});

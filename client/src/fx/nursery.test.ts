import { describe, expect, it } from 'vitest';
import { NURSERY_FX } from './nursery';

describe('NURSERY_FX', () => {
  const entries = Object.entries(NURSERY_FX);

  it.each(entries)('%s: id가 pixelfx 카탈로그의 실제 이펙트와 일치한다', async (_name, preset) => {
    const mod = (await import(`pixelfx/fx/${preset.id}`)) as { meta: unknown };
    expect(mod.meta).toBe(preset.effect.meta);
  });

  it.each(entries)('%s: 루프 이펙트만 재생 시간이 있다', (_name, preset) => {
    if (preset.effect.meta.loop) expect(preset.playSeconds).toBeGreaterThan(0);
    else expect(preset.playSeconds).toBeUndefined();
  });
});

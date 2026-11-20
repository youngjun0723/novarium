import { describe, expect, it } from 'vitest';
import { SPELL_FX } from './presets';

describe('SPELL_FX', () => {
  const entries = Object.entries(SPELL_FX);

  it('MVP 마법 6종이 모두 있다', () => {
    expect(entries.map(([code]) => code).sort()).toEqual([
      'FIRE_1',
      'FIRE_2',
      'FIRE_3',
      'FROST_1',
      'FROST_2',
      'FROST_3',
    ]);
  });

  it.each(entries)(
    '%s: id가 pixelfx 카탈로그의 실제 이펙트 파일과 일치한다',
    async (_code, preset) => {
      const mod = (await import(`pixelfx/fx/${preset.id}`)) as { meta: unknown };
      expect(mod.meta).toBe(preset.effect.meta);
    },
  );

  it.each(entries)('%s: act 설정과 루프 재생 시간이 이펙트 종류와 맞다', async (_code, preset) => {
    const mod = (await import(`pixelfx/fx/${preset.id}`)) as { act?: unknown };
    if (preset.act) expect(mod.act).toBeDefined();
    if (preset.effect.meta.loop) expect(preset.playSeconds).toBeGreaterThan(0);
    else expect(preset.playSeconds).toBeUndefined();
  });
});

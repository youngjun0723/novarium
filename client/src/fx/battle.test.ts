import { describe, expect, it } from 'vitest';
import { BATTLE_SPELL_FX, EVENT_FX } from './battle';

const all = [
  ...Object.entries(BATTLE_SPELL_FX).map(([k, v]) => [`spell ${k}`, v] as const),
  ...Object.entries(EVENT_FX).map(([k, v]) => [`event ${k}`, v] as const),
];

describe('전투 이펙트 (docs/06-이펙트매핑.md §1-1)', () => {
  it('MVP 마법 6종 모두 전투 연출이 있다', () => {
    expect(Object.keys(BATTLE_SPELL_FX).sort()).toEqual([
      'FIRE_1',
      'FIRE_2',
      'FIRE_3',
      'FROST_1',
      'FROST_2',
      'FROST_3',
    ]);
  });

  it.each(all)('%s: id가 pixelfx 카탈로그의 실제 이펙트와 일치한다', async (_name, preset) => {
    const mod = (await import(`pixelfx/fx/${preset.id}`)) as { meta: unknown };
    expect(mod.meta).toBe(preset.effect.meta);
  });

  it.each(all)(
    '%s: 전투에서는 act(캐릭터 그림)를 쓰지 않고, 루프면 재생 시간이 있다',
    (_n, preset) => {
      expect(preset.act).toBe(false);
      if (preset.effect.meta.loop) expect(preset.playSeconds).toBeGreaterThan(0);
      else expect(preset.playSeconds).toBeUndefined();
    },
  );
});

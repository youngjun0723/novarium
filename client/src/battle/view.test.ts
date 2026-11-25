import { describe, expect, it } from 'vitest';
import type { BattleEvent, BattleResponse, BattleUnit } from '../api';
import { MAPS } from '../data/maps';
import { applyEvent, commandBody, destinationAfter, menuFor, rewind, spellCost } from './view';

const unit = (over: Partial<BattleUnit>): BattleUnit => ({
  id: 0,
  side: 'ALLY',
  kind: 'STUDENT',
  code: '루미',
  element: 'FROST',
  hp: 60,
  maxHp: 60,
  mp: 20,
  maxMp: 20,
  gauge: 0,
  guarding: false,
  alive: true,
  spells: [],
  ...over,
});

const FROST_1 = {
  code: 'FROST_1',
  element: 'FROST' as const,
  target: 'SINGLE' as const,
  mpCost: 3,
  cooldownLeft: 0,
};

const battle = (over: Partial<BattleResponse>): BattleResponse => ({
  id: 1,
  field: 'FROSTMIST_SHORE',
  fleeable: true,
  status: 'ONGOING',
  turn: 0,
  actorId: 0,
  units: [
    unit({ spells: [FROST_1] }),
    unit({ id: 1, side: 'ENEMY', kind: 'MONSTER', code: 'SNOW_HARE', maxHp: 28, hp: 28 }),
    unit({
      id: 2,
      side: 'ENEMY',
      kind: 'MONSTER',
      code: 'SNOW_HARE',
      maxHp: 28,
      hp: 0,
      alive: false,
    }),
  ],
  events: [],
  ...over,
});

describe('이벤트를 되돌려 명령 전 상태 만들기', () => {
  it('피해·쓰러짐·MP 사용을 되돌리고, 다시 적용하면 서버 최종 상태와 같다', () => {
    const events: BattleEvent[] = [
      { type: 'SPELL_CAST', actor: 0, spellCode: 'FROST_1', mpCost: 3 },
      { type: 'HIT', actor: 0, target: 2, spellCode: 'FROST_1', damage: 15, hpLeft: 0 },
      { type: 'DEFEATED', target: 2 },
      { type: 'HIT', actor: 1, target: 0, damage: 6, hpLeft: 54 },
    ];
    const final = battle({ events }).units.map((u) => (u.id === 0 ? { ...u, hp: 54, mp: 17 } : u));

    const before = rewind(final, events);

    expect(before[0]).toMatchObject({ hp: 60, mp: 20 });
    expect(before[2]).toMatchObject({ hp: 15, alive: true });
    expect(events.reduce(applyEvent, before)).toEqual(final);
  });

  it('되돌린 HP는 최대치를 넘지 않는다 (넘치게 맞은 경우)', () => {
    const final = [unit({ id: 1, side: 'ENEMY', hp: 0, maxHp: 28, alive: false })];
    const events: BattleEvent[] = [
      { type: 'HIT', actor: 0, target: 1, damage: 99, hpLeft: 0 },
      { type: 'DEFEATED', target: 1 },
    ];

    expect(rewind(final, events)[0]).toMatchObject({ hp: 28, alive: true });
  });

  it('대기는 표시만 켜고, 원래 배열은 바꾸지 않는다 (불변)', () => {
    const units = [unit({})];
    const next = applyEvent(units, { type: 'WAITED', actor: 0 });

    expect(next[0].guarding).toBe(true);
    expect(units[0].guarding).toBe(false);
  });
});

describe('행동 메뉴', () => {
  it('학생 차례: 때리기·마법(MP 확인)·대기·도망, 대상은 살아 있는 적만', () => {
    const menu = menuFor(battle({}));

    expect(menu?.actor.id).toBe(0);
    expect(menu?.targets.map((u) => u.id)).toEqual([1]);
    expect(menu?.spells).toEqual([{ spell: FROST_1, usable: true }]);
    expect(menu?.canFlee).toBe(true);
  });

  it('MP가 모자라거나 쿨타임이면 그 마법은 못 쓴다', () => {
    const b = battle({});
    b.units[0] = unit({
      mp: 2,
      spells: [FROST_1, { ...FROST_1, code: 'X', mpCost: 0, cooldownLeft: 1 }],
    });

    expect(menuFor(b)?.spells.map((s) => s.usable)).toEqual([false, false]);
  });

  it('끝난 전투나 차례가 없으면 메뉴 없음', () => {
    expect(menuFor(battle({ status: 'WON', actorId: undefined }))).toBeNull();
  });

  it('도망칠 수 없는 전투(진급 시험 등)면 도망 버튼이 없다', () => {
    expect(menuFor(battle({ fleeable: false }))?.canFlee).toBe(false);
  });

  it('아이템 대상은 살아 있는 아군 (학생·펫, docs/03 §7.2)', () => {
    const b = battle({});
    b.units.push(unit({ id: 3, kind: 'PET', code: 'PIKO' }));
    b.units.push(unit({ id: 4, kind: 'PET', code: 'MOCHI', alive: false, hp: 0 }));
    expect(menuFor(b)?.allies.map((u) => u.id)).toEqual([0, 3]);
  });

  it('펫 차례에는 도망이 없다', () => {
    const b = battle({ actorId: 3 });
    b.units.push(unit({ id: 3, kind: 'PET', code: 'EMBER_FOX' }));

    expect(menuFor(b)?.canFlee).toBe(false);
  });
});

describe('명령 본문', () => {
  it('서버가 준 turn과 지금 차례 유닛으로 만든다', () => {
    const b = battle({ turn: 4 });

    expect(commandBody(b, { action: 'ATTACK', target: 1 })).toEqual({
      turn: 4,
      actor: 0,
      action: 'ATTACK',
      target: 1,
    });
    expect(commandBody(b, { action: 'SPELL', spellCode: 'FROST_1', target: 1 })).toMatchObject({
      action: 'SPELL',
      spellCode: 'FROST_1',
    });
    expect(commandBody(b, { action: 'WAIT' })).toEqual({ turn: 4, actor: 0, action: 'WAIT' });
  });
});

describe('끝난 뒤 돌아갈 곳', () => {
  const back = { map: 'frostmist' as const, at: { x: 66, y: 68 } };

  it('승리·도망은 닿았던 들판 자리로', () => {
    expect(destinationAfter('WON', back, MAPS)).toEqual(back);
    expect(destinationAfter('FLED', back, MAPS)).toEqual(back);
  });

  it('패배하면 그 들판과 이어진 마을로 (docs/03 §2.5)', () => {
    expect(destinationAfter('LOST', back, MAPS)).toEqual({ map: 'frost', arrive: 'arrive-field' });
    // 다른 들판에서 닿아 이어진 전투면, 전투가 속한 들판의 마을로
    expect(destinationAfter('LOST', { map: 'ashwind' }, MAPS, 'FROSTMIST_SHORE')).toEqual({
      map: 'frost',
      arrive: 'arrive-field',
    });
    expect(destinationAfter('LOST', { map: 'ashwind' }, MAPS)).toEqual({
      map: 'ember',
      arrive: 'arrive-field',
    });
  });
});

describe('spellCost', () => {
  const spell = { code: 'X', element: 'FIRE' as const, target: 'SINGLE' as const };
  it('마법은 MP, 펫 스킬은 쿨타임이 남았을 때만 표시한다', () => {
    expect(spellCost({ ...spell, mpCost: 3, cooldownLeft: 0 })).toBe(' (MP 3)');
    expect(spellCost({ ...spell, mpCost: 0, cooldownLeft: 2 })).toBe(' (쿨타임 2)');
    expect(spellCost({ ...spell, mpCost: 0, cooldownLeft: 0 })).toBe('');
  });
});

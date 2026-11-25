// 전투 화면의 상태 계산 (Phaser 없음, Vitest). 판정은 서버가 하고, 여기서는 서버 응답을 연출 순서대로 펼치기만 한다.
import type {
  BattleEvent,
  BattleResponse,
  BattleSpell,
  BattleStatus,
  BattleUnit,
  Field,
} from '../api';
import type { MapDef, MapId } from '../data/maps';
import type { WorldData } from '../scenes/WorldScene';

const update = (
  units: readonly BattleUnit[],
  id: number | undefined,
  f: (u: BattleUnit) => BattleUnit,
) => units.map((u) => (u.id === id ? f(u) : u));

/** 이벤트 하나를 적용한 새 유닛 목록 (원래 배열은 그대로) */
export function applyEvent(units: readonly BattleUnit[], e: BattleEvent): BattleUnit[] {
  switch (e.type) {
    case 'HIT':
      return update(units, e.target, (u) => ({ ...u, hp: e.hpLeft ?? u.hp }));
    case 'SPELL_CAST':
      return update(units, e.actor, (u) => ({ ...u, mp: u.mp - (e.mpCost ?? 0) }));
    case 'ITEM_USED':
      return update(units, e.target, (u) => ({
        ...u,
        hp: u.hp + (e.hpHealed ?? 0),
        mp: u.mp + (e.mpRestored ?? 0),
      }));
    case 'WAITED':
      return update(units, e.actor, (u) => ({ ...u, guarding: true }));
    case 'DEFEATED':
      return update(units, e.target, (u) => ({ ...u, alive: false }));
    default:
      return [...units];
  }
}

/**
 * 서버가 준 최종 상태에서 이벤트를 거꾸로 되돌려 "명령 전" 화면 상태를 만든다.
 * 이전 응답을 들고 있지 않아도(새로고침·이어하기) 이벤트를 처음부터 연출할 수 있다.
 * 넘치게 맞은 피해는 원래 HP를 알 수 없어 최대치로 자른다 (연출용 근사).
 */
export function rewind(final: readonly BattleUnit[], events: readonly BattleEvent[]): BattleUnit[] {
  let units = [...final];
  for (let i = events.length - 1; i >= 0; i--) {
    const e = events[i];
    switch (e.type) {
      case 'HIT':
        units = update(units, e.target, (u) => ({
          ...u,
          hp: Math.min(u.maxHp, (e.hpLeft ?? u.hp) + (e.damage ?? 0)),
        }));
        break;
      case 'SPELL_CAST':
        units = update(units, e.actor, (u) => ({ ...u, mp: u.mp + (e.mpCost ?? 0) }));
        break;
      case 'ITEM_USED':
        units = update(units, e.target, (u) => ({
          ...u,
          hp: u.hp - (e.hpHealed ?? 0),
          mp: u.mp - (e.mpRestored ?? 0),
        }));
        break;
      case 'WAITED':
        units = update(units, e.actor, (u) => ({ ...u, guarding: false }));
        break;
      case 'DEFEATED':
        units = update(units, e.target, (u) => ({ ...u, alive: true }));
        break;
      default:
        break;
    }
  }
  return units;
}

export interface SpellChoice {
  spell: BattleUnit['spells'][number];
  usable: boolean;
}

export interface Menu {
  actor: BattleUnit;
  /** 때리기·한 명 대상 마법을 고를 수 있는 적 */
  targets: BattleUnit[];
  /** 물약을 쓸 수 있는 살아 있는 아군 (학생·펫) */
  allies: BattleUnit[];
  spells: SpellChoice[];
  /** 도망은 학생만, 도망칠 수 있는 전투에서만 (docs/03 §2.3) */
  canFlee: boolean;
}

/** 지금 명령할 수 있는 것. 서버도 같은 검사를 하므로 여기서는 버튼을 막는 용도 */
export function menuFor(battle: BattleResponse): Menu | null {
  if (battle.status !== 'ONGOING' || battle.actorId === undefined) return null;
  const actor = battle.units.find((u) => u.id === battle.actorId);
  if (!actor) return null;
  return {
    actor,
    targets: battle.units.filter((u) => u.side === 'ENEMY' && u.alive),
    allies: battle.units.filter((u) => u.side === 'ALLY' && u.alive),
    spells: actor.spells.map((spell) => ({
      spell,
      usable: spell.cooldownLeft === 0 && actor.mp >= spell.mpCost,
    })),
    canFlee: actor.kind === 'STUDENT' && battle.fleeable,
  };
}

export type Command =
  | { action: 'ATTACK'; target: number }
  | { action: 'SPELL'; spellCode: string; target?: number }
  | { action: 'ITEM'; itemCode: string; target: number }
  | { action: 'WAIT' }
  | { action: 'FLEE' };

/** 서버가 준 turn을 함께 보낸다 — 재시도·연타로 두 번 가도 서버가 한 번만 반영한다 (409) */
export function commandBody(battle: BattleResponse, command: Command) {
  return { turn: battle.turn, actor: battle.actorId, ...command };
}

/**
 * 전투가 끝난 뒤 갈 곳: 승리·도망은 닿았던 들판 자리, 패배는 전투가 속한 들판과 이어진 마을 (HP 1).
 * 다른 들판의 진행 중 전투가 이어졌을 수 있어 battleField(서버 값)를 먼저 본다.
 */
export function destinationAfter(
  status: BattleStatus,
  back: WorldData,
  maps: Readonly<Record<MapId, MapDef>>,
  battleField?: Field | null,
): WorldData {
  if (status !== 'LOST') return back;
  const field = fieldMap(maps, battleField) ?? maps[back.map ?? 'hub'];
  const home = Object.values(field.links)[0];
  return home ? { map: home.to, arrive: home.arrive } : { map: 'hub' };
}

/** 서버 들판 코드 → 그 들판 맵 */
export function fieldMap(
  maps: Readonly<Record<MapId, MapDef>>,
  field: Field | null | undefined,
): MapDef | undefined {
  return field ? Object.values(maps).find((m) => m.encounter?.field === field) : undefined;
}

/** 마법 버튼 뒤에 붙는 비용 표시: 마법은 MP, 펫 스킬(MP 0)은 쿨타임이 남았을 때만 */
export function spellCost(spell: BattleSpell): string {
  if (spell.mpCost > 0) return ` (MP ${spell.mpCost})`;
  if (spell.cooldownLeft > 0) return ` (쿨타임 ${spell.cooldownLeft})`;
  return '';
}

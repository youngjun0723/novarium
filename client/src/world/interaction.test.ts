import { describe, expect, it } from 'vitest';
import { findTalkTarget } from './interaction';

const npcs = [
  { code: 'a', x: 100, y: 100 },
  { code: 'b', x: 130, y: 100 },
];

describe('findTalkTarget', () => {
  it('범위 안에서 가장 가까운 NPC를 고른다', () => {
    expect(findTalkTarget({ x: 120, y: 100 }, npcs, 24)?.code).toBe('b');
    expect(findTalkTarget({ x: 108, y: 100 }, npcs, 24)?.code).toBe('a');
  });

  it('범위 밖이면 없다', () => {
    expect(findTalkTarget({ x: 200, y: 200 }, npcs, 24)).toBeUndefined();
  });

  it('NPC가 없으면 없다', () => {
    expect(findTalkTarget({ x: 0, y: 0 }, [], 24)).toBeUndefined();
  });
});

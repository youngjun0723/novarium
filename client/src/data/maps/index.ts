// 맵 레지스트리: 맵 데이터 + 이동문 링크 + 분위기 이펙트. 링크 무결성은 registry.test.ts가 확인한다.
import type { Element, Field } from '../../api';
import type { MapLink } from '../../world/links';
import { ASHWIND_LEGEND, ASHWIND_MAP } from './ashwind';
import { DORM_LEGEND, DORM_MAP } from './dorm';
import type { Legend } from '../../world/tilemap';
import { EMBER_LEGEND, EMBER_MAP } from './ember';
import { FROST_LEGEND, FROST_MAP } from './frost';
import { FROSTMIST_LEGEND, FROSTMIST_MAP } from './frostmist';
import { HUB_LEGEND, HUB_MAP } from './hub';

export type MapId = 'hub' | 'ember' | 'frost' | 'ashwind' | 'frostmist' | 'dorm';

/** src/fx/ambient.ts의 분위기 이펙트 이름 (데이터는 pixelfx를 직접 모른다) */
export type AmbientKey = 'torch' | 'brazier' | 'blizzard' | 'aurora';

/** rest = 온실 쉼터 문, quests = 게시판 부엉이 '노트'의 퀘스트 게시판, room = 기숙사 내 방 문 */
export type SpotKind = 'rest' | 'quests' | 'room';

export interface MapDef {
  id: MapId;
  /** 도착할 때 잠깐 보여 줄 장소 이름 */
  title: string;
  rows: readonly string[];
  legend: Legend;
  /** 문 마커 → 목적지 */
  links: Readonly<Record<string, MapLink & { to: MapId }>>;
  /** 마커 위치에 놓는 루프 이펙트 */
  props?: readonly { marker: string; effect: AmbientKey }[];
  /** 화면 전체에 깔리는 날씨 (alpha로 세기 조절) */
  weather?: readonly { effect: AmbientKey; alpha: number }[];
  /** 다가가서 Space·E로 쓰는 시설 (NPC처럼 칸은 막혀 있다) */
  spots?: readonly { marker: string; kind: SpotKind }[];
  /** 들판이면: 서버 들판 코드, 심볼 자리 마커, 심볼 색(원소). 몬스터 구성은 서버가 정한다 */
  encounter?: { field: Field; marker: string; element: Element };
}

export const MAPS: Readonly<Record<MapId, MapDef>> = {
  hub: {
    id: 'hub',
    title: '노바리움 본관',
    rows: HUB_MAP,
    legend: HUB_LEGEND,
    links: {
      'door-fire': { to: 'ember', arrive: 'spawn' },
      'door-frost': { to: 'frost', arrive: 'spawn' },
      'door-dorm': { to: 'dorm', arrive: 'spawn' },
    },
    spots: [
      { marker: 'greenhouse', kind: 'rest' },
      { marker: 'board', kind: 'quests' },
    ],
  },
  ember: {
    id: 'ember',
    title: '잿불 언덕',
    rows: EMBER_MAP,
    legend: EMBER_LEGEND,
    links: {
      'door-hub': { to: 'hub', arrive: 'arrive-fire' },
      'door-field': { to: 'ashwind', arrive: 'spawn' },
    },
    props: [
      { marker: 'torch', effect: 'torch' },
      { marker: 'brazier', effect: 'brazier' },
    ],
  },
  frost: {
    id: 'frost',
    title: '서리호수 마을',
    rows: FROST_MAP,
    legend: FROST_LEGEND,
    links: {
      'door-hub': { to: 'hub', arrive: 'arrive-frost' },
      'door-field': { to: 'frostmist', arrive: 'spawn' },
    },
    // 오로라는 하늘 배경용 이펙트라 내려다보는 맵에선 은은하게만, 눈보라는 "약하게" (06-이펙트매핑.md)
    weather: [
      { effect: 'aurora', alpha: 0.25 },
      { effect: 'blizzard', alpha: 0.4 },
    ],
  },
  ashwind: {
    id: 'ashwind',
    title: '재바람 들판',
    rows: ASHWIND_MAP,
    legend: ASHWIND_LEGEND,
    links: { 'door-town': { to: 'ember', arrive: 'arrive-field' } },
    encounter: { field: 'ASHWIND_PLAINS', marker: 'symbol', element: 'FIRE' },
  },
  dorm: {
    id: 'dorm',
    title: '기숙사 별채',
    rows: DORM_MAP,
    legend: DORM_LEGEND,
    links: { 'door-hub': { to: 'hub', arrive: 'arrive-dorm' } },
    spots: [{ marker: 'room', kind: 'room' }],
  },
  frostmist: {
    id: 'frostmist',
    title: '얼음안개 물가',
    rows: FROSTMIST_MAP,
    legend: FROSTMIST_LEGEND,
    links: { 'door-town': { to: 'frost', arrive: 'arrive-field' } },
    encounter: { field: 'FROSTMIST_SHORE', marker: 'symbol', element: 'FROST' },
    weather: [{ effect: 'blizzard', alpha: 0.3 }],
  },
};

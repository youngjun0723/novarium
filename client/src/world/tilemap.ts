// 문자 격자로 쓴 맵 데이터를 타일 번호·충돌·마커로 바꾼다. Phaser에 의존하지 않아 단위 테스트가 쉽다.

export interface Point {
  x: number;
  y: number;
}

export interface LegendEntry {
  /** 타일 번호, 또는 위치에 따라 고르는 함수 (바닥 체크무늬 등) */
  tile: number | ((x: number, y: number) => number);
  solid: boolean;
  /** 위치를 따로 모아 둘 이름 (spawn, door-fire …) */
  marker?: string;
}

export type Legend = Readonly<Record<string, LegendEntry>>;

export interface ParsedMap {
  width: number;
  height: number;
  /** tiles[y][x] */
  tiles: number[][];
  solid: boolean[][];
  spawn: Point;
  markers: Record<string, Point[]>;
}

export function parseMap(rows: readonly string[], legend: Legend): ParsedMap {
  if (rows.length === 0) throw new Error('맵이 비어 있습니다');
  const width = rows[0].length;
  const tiles: number[][] = [];
  const solid: boolean[][] = [];
  const markers: Record<string, Point[]> = {};

  rows.forEach((row, y) => {
    if (row.length !== width) {
      throw new Error(`맵 행 ${y}의 길이가 ${row.length}입니다 (기대 ${width})`);
    }
    tiles.push([]);
    solid.push([]);
    [...row].forEach((ch, x) => {
      const entry = legend[ch];
      if (!entry) throw new Error(`맵 (${x}, ${y})의 '${ch}'가 범례에 없습니다`);
      tiles[y].push(typeof entry.tile === 'function' ? entry.tile(x, y) : entry.tile);
      solid[y].push(entry.solid);
      if (entry.marker) (markers[entry.marker] ??= []).push({ x, y });
    });
  });

  const spawns = markers.spawn ?? [];
  if (spawns.length !== 1) throw new Error(`스폰(@)은 하나여야 합니다 (지금 ${spawns.length}개)`);

  return { width, height: rows.length, tiles, solid, spawn: spawns[0], markers };
}

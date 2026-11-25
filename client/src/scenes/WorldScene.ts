import Phaser from 'phaser';
import { ApiError, battles, type Student } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { MAPS, type MapDef, type MapId, type SpotKind } from '../data/maps';
import { NPCS, type NpcDef } from '../data/npcs';
import { AMBIENT } from '../fx/ambient';
import { FxLayer } from '../fx/FxLayer';
import { PLAYER_HEIGHT, playerTexture } from '../gfx/playerTexture';
import { SHOP_NAMES } from '../shop/view';
import { SYMBOL_SIZE, symbolTexture } from '../gfx/symbolTexture';
import { ensureTileset } from '../gfx/tileset';
import { DialogBox } from '../ui/dialogBox';
import { MissionTalk } from '../ui/missionTalk';
import { Panel } from '../ui/overlay';
import { QuestPanel } from '../ui/questPanel';
import { ShopPanel } from '../ui/shopPanel';
import { StatusHud } from '../ui/statusHud';
import { findTalkTarget } from '../world/interaction';
import { linkAt, linkIndex, markerPoint, type LinkIndex } from '../world/links';
import { velocityFor } from '../world/movement';
import {
  RespawnTimers,
  createSymbol,
  stepSymbol,
  touches,
  type SymbolState,
  type WanderConfig,
} from '../world/symbols';
import { parseMap, type ParsedMap } from '../world/tilemap';
import { TILE_SIZE } from '../world/tiles';
import type { BattleData } from './BattleScene';
import type { LessonData } from './LessonScene';
import type { NurseryData } from './NurseryScene';
import type { DormData } from './DormScene';
import type { RestData } from './RestScene';
import type { TitleData } from './TitleScene';
import type { TransitionScene } from './TransitionScene';

const WALK_SPEED = 72; // px/s

/** 들판 심볼: 집 반경 2칸을 천천히 돌아다닌다 */
const WANDER: WanderConfig = {
  tileSize: TILE_SIZE,
  radiusTiles: 2,
  speed: 20,
  pauseMs: [600, 1800],
};
/** 발밑 사이 이 거리(px) 안이면 닿은 것 */
const CONTACT_RADIUS = 10;
/** 전투에서 돌아온 직후 바로 옆 심볼에 다시 닿지 않게 잠깐 무시 */
const CONTACT_GRACE_MS = 1500;
/** 닿은 심볼은 30초 뒤 다시 나타난다 (docs/03 §3.1). 장소를 오가도 유지되게 씬 밖에 둔다 */
const RESPAWN = new RespawnTimers(30_000);

interface FieldSymbol {
  key: string;
  state: SymbolState;
  sprite: Phaser.GameObjects.Image;
  /** 위아래 흔들림 박자를 심볼마다 어긋나게 */
  phase: number;
}

export interface WorldData {
  map?: MapId;
  /** 도착 마커 (기본: 맵의 스폰) */
  arrive?: string;
  /** 도착 위치(px, 발밑). 전투에서 돌아올 때 닿았던 자리로 */
  at?: { x: number; y: number };
}

type MoveKeys = Record<
  'up' | 'down' | 'left' | 'right' | 'w' | 'a' | 's' | 'd',
  Phaser.Input.Keyboard.Key
>;

/** 걸어 다니는 장소(본관·마을). 이동문을 밟으면 전환 이펙트와 함께 다른 장소로 간다 */
export class WorldScene extends Phaser.Scene {
  private def!: MapDef;
  private arrive = 'spawn';
  private at?: { x: number; y: number };
  private symbols: FieldSymbol[] = [];
  /** 이 시각(scene time) 전에는 심볼과 닿아도 무시 */
  private contactAfter = 0;
  /** 전투 화면에 넘길 학생 정보 (외형) */
  private student: Student | null = null;
  /**
   * create()마다 1씩 오른다. Phaser는 맵이 바뀌어도 같은 WorldScene 객체를 다시 쓰므로,
   * 전투 시작 응답이 늦게 와도 그사이 다른 맵으로 갔으면 번호가 달라 무시할 수 있다
   */
  private generation = 0;
  private map!: ParsedMap;
  private links!: LinkIndex<MapDef['links'][string]>;
  private layer!: Phaser.Tilemaps.TilemapLayer;
  private player: Phaser.Physics.Arcade.Sprite | null = null;
  private keys: MoveKeys | null = null;
  private hud!: StatusHud;
  private walkTime = 0;
  private leaving = false;
  /** 이 장소의 분위기 이펙트 레이어. 씬이 다시 시작될 때마다 새로 만든다 */
  private fxLayers: FxLayer[] = [];
  private npcs: { code: string; x: number; y: number; def: NpcDef }[] = [];
  /** 다가가서 쓰는 시설 (온실 쉼터 문·퀘스트 게시판) */
  private places: { code: string; x: number; y: number; kind: SpotKind }[] = [];
  private dialog!: DialogBox;
  private talkKeys: Phaser.Input.Keyboard.Key[] = [];
  /** 말 걸 수 있는 NPC 머리 위의 말풍선 */
  private bubble!: Phaser.GameObjects.Graphics;

  constructor() {
    super('World');
  }

  init(data: WorldData): void {
    this.def = MAPS[data.map ?? 'hub'];
    this.arrive = data.arrive ?? 'spawn';
    this.at = data.at;
  }

  create(): void {
    this.generation++;
    this.player = null;
    this.leaving = false;
    this.fxLayers = [];
    this.map = parseMap(this.def.rows, this.def.legend);
    this.links = linkIndex(this.map, this.def.links);
    this.buildTilemap();

    const width = this.map.width * TILE_SIZE;
    const height = this.map.height * TILE_SIZE;
    this.physics.world.setBounds(0, 0, width, height);
    this.cameras.main.setBounds(0, 0, width, height).setRoundPixels(true);

    this.addAmbience(width, height);
    this.spawnNpcs();
    this.placeSpots();
    this.spawnSymbols();
    this.dialog = new DialogBox(this);
    this.bubble = this.add.graphics().setDepth(4000);
    this.bindKeys();
    this.showPlaceName();

    this.hud = new StatusHud(this, (student) => this.spawnPlayer(student));
    void this.hud.load();
  }

  update(time: number, delta: number): void {
    this.hud.update(time);
    for (const layer of this.fxLayers) layer.update(delta);
    this.updateSymbols(time, delta);
    if (!this.player || !this.keys) return;
    if (this.handleTalk()) {
      this.player.setVelocity(0, 0);
      return;
    }
    if (this.leaving) {
      this.player.setVelocity(0, 0);
      return;
    }
    const k = this.keys;
    const v = velocityFor(
      {
        up: k.up.isDown || k.w.isDown,
        down: k.down.isDown || k.s.isDown,
        left: k.left.isDown || k.a.isDown,
        right: k.right.isDown || k.d.isDown,
      },
      WALK_SPEED,
    );
    this.player.setVelocity(v.x, v.y);
    if (v.x !== 0) this.player.setFlipX(v.x < 0);

    // 걸을 때만 위아래로 살짝 흔들어 걷는 느낌을 준다 (스프라이트 애니메이션은 후속)
    const moving = v.x !== 0 || v.y !== 0;
    this.walkTime = moving ? this.walkTime + delta : 0;
    const bob = Math.floor(this.walkTime / 120) % 2;
    this.player.setDisplayOrigin(this.player.width / 2, PLAYER_HEIGHT - 2 + bob);
    // Arcade 몸통 위치는 표시 원점에 따라 움직이므로, 같은 양만큼 오프셋을 보정해 충돌 박스는 제자리에 둔다
    this.player.body?.setOffset(3, PLAYER_HEIGHT - 8 + bob);
    this.player.setDepth(this.player.y);

    this.checkDoor();
  }

  private buildTilemap(): void {
    const tilemap = this.make.tilemap({
      data: this.map.tiles,
      tileWidth: TILE_SIZE,
      tileHeight: TILE_SIZE,
    });
    const tileset = tilemap.addTilesetImage(
      ensureTileset(this),
      undefined,
      TILE_SIZE,
      TILE_SIZE,
      0,
      0,
    );
    if (!tileset) throw new Error('타일셋을 붙일 수 없습니다');
    const layer = tilemap.createLayer(0, tileset, 0, 0);
    // Phaser 4는 GPU 레이어를 돌려줄 수도 있는데, Arcade 충돌에는 일반 레이어가 필요하다
    if (!(layer instanceof Phaser.Tilemaps.TilemapLayer)) {
      throw new Error('타일 레이어를 만들 수 없습니다');
    }
    this.layer = layer;
    // 충돌은 타일 번호가 아니라 맵 데이터의 solid로 정한다 (같은 그림이라도 막힘 여부가 다를 수 있어서)
    this.map.solid.forEach((row, y) =>
      row.forEach((blocked, x) => {
        if (blocked) layer.getTileAt(x, y)?.setCollision(true, true, true, true);
      }),
    );
  }

  /** 마을 분위기: 마커 위치의 횃불·화로(월드), 화면 전체 날씨(화면 고정) */
  private addAmbience(width: number, height: number): void {
    if (this.def.props?.length) {
      // 맵 전체 크기 레이어라 카메라와 따로 맞출 필요가 없다 (이펙트가 없으면 합성도 안 함)
      const world = new FxLayer(this, { width, height, backDepth: 1, frontDepth: 5000 });
      for (const prop of this.def.props) {
        for (const p of this.map.markers[prop.marker] ?? []) {
          world.spawn(AMBIENT[prop.effect], {
            x: p.x * TILE_SIZE + TILE_SIZE / 2,
            y: p.y * TILE_SIZE + TILE_SIZE,
            seed: p.x * 31 + p.y,
          });
        }
      }
      // scene.events 리스너는 씬 재시작 후에도 남으므로 쓰지 않고 update()에서 직접 갱신한다
      this.fxLayers.push(world);
    }
    for (const weather of this.def.weather ?? []) {
      const layer = new FxLayer(this, {
        width: GAME_WIDTH,
        height: GAME_HEIGHT,
        fixed: true,
        alpha: weather.alpha,
        backDepth: 6000,
        frontDepth: 6001,
      });
      const effect = AMBIENT[weather.effect];
      const [ox, oy] = effect.meta.origin ?? [0, 0];
      layer.spawn(effect, { x: ox, y: oy });
      this.fxLayers.push(layer);
    }
  }

  /** 이 장소의 NPC를 맵 마커 위치에 세운다 (그 칸은 맵 데이터에서 이미 막혀 있다) */
  private spawnNpcs(): void {
    this.npcs = NPCS.filter((npc) => npc.map === this.def.id).map((def) => {
      const p = markerPoint(this.map, def.marker);
      const x = p.x * TILE_SIZE + TILE_SIZE / 2;
      const y = p.y * TILE_SIZE + TILE_SIZE - 2;
      this.add
        .image(x, y, playerTexture(this, def.appearance, def.element))
        .setDisplayOrigin(8, PLAYER_HEIGHT - 2)
        .setDepth(y);
      return { code: def.code, x, y, def };
    });
  }

  /** 시설 자리 (칸은 맵 데이터에서 이미 막혀 있다). 말풍선·Space는 NPC와 같게 */
  private placeSpots(): void {
    this.places = (this.def.spots ?? []).map((spot) => {
      const p = markerPoint(this.map, spot.marker);
      return {
        code: `spot:${spot.marker}`,
        x: p.x * TILE_SIZE + TILE_SIZE / 2,
        y: p.y * TILE_SIZE + TILE_SIZE - 2,
        kind: spot.kind,
      };
    });
  }

  /**
   * 대화 처리. 대화 중이면 true를 돌려 이동을 막는다.
   * 가까운 NPC 머리 위에 말풍선을 띄우고, Space·Enter·E로 말을 걸거나 다음 줄로 넘긴다.
   */
  private handleTalk(): boolean {
    const pressed = this.talkKeys.some((key) => Phaser.Input.Keyboard.JustDown(key));
    if (this.dialog.isOpen) {
      this.bubble.clear();
      if (pressed) this.dialog.advance();
      return this.dialog.isOpen;
    }
    if (!this.player || this.leaving) return false;
    const target = findTalkTarget(
      { x: this.player.x, y: this.player.y },
      [...this.npcs, ...this.places],
      24,
    );
    this.bubble.clear();
    if (!target) return false;
    this.drawBubble(target.x, target.y - PLAYER_HEIGHT + 2);
    if ('kind' in target) {
      if (pressed) this.useSpot(target.kind);
      return pressed;
    }
    if (pressed) {
      const def = target.def;
      this.dialog.open(`${def.title} ${def.name}`, def.lines, () => this.afterTalk(def));
      return true;
    }
    return false;
  }

  /**
   * 대화가 끝나면 서버에 대화를 기록하고, 이 NPC의 미션(수락·보고·시험)을 제안한다.
   * 제안할 미션이 없으면 수호관은 강의실 안내로. 고르는 동안은 움직이지 않는다.
   */
  private afterTalk(def: NpcDef): void {
    const player = this.player;
    if (!player) return;
    this.leaving = true;
    player.setVelocity(0, 0);
    const generation = this.generation;
    const alive = () => generation === this.generation && this.sys.isActive();
    const release = () => {
      if (alive()) this.leaving = false;
    };
    this.hud.closePanels();
    void new MissionTalk(this, def, {
      done: release,
      nothing: () => this.offerVisit(def, release),
      examStarted: (battle) => {
        const student = this.student;
        if (!student) {
          release();
          return;
        }
        const back: WorldData = { map: this.def.id, at: { x: player.x, y: player.y } };
        const go = () => this.scene.start('Battle', { battle, back, student } satisfies BattleData);
        const cam = this.cameras.main;
        const focus = { x: player.x - cam.scrollX, y: player.y - 12 - cam.scrollY };
        const transition = this.scene.get('Transition') as TransitionScene;
        if (!transition.play(focus, go)) go();
      },
      studentChanged: () => void this.hud.load(),
      authLost: () =>
        this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData),
      alive,
    }).start();
  }

  /**
   * 대화가 끝나면 이 NPC에게서 할 수 있는 것(강의실·돌봄소·상점)을 고르게 한다.
   * 고르는 동안·상점을 보는 동안은 움직이지 않는다. 할 게 없으면 release
   */
  private offerVisit(def: NpcDef, release: () => void): void {
    const player = this.player;
    if (!player) return;
    const back: WorldData = { map: this.def.id, at: { x: player.x, y: player.y } };
    // 상점을 닫거나 '다음에'를 고르면 HUD 잠금을 풀고 다시 걷게 한다
    const done = () => {
      this.hud.setLocked(false);
      release();
    };
    const choices: { label: string; go: () => void }[] = [];
    const element = def.classroom;
    if (element) {
      choices.push({
        label: '수업 듣기',
        go: () =>
          this.scene.start('Lesson', { element, teacher: def.name, back } satisfies LessonData),
      });
    }
    if (def.nursery) {
      choices.push({
        label: '돌봄소 가기',
        go: () => this.scene.start('Nursery', { back } satisfies NurseryData),
      });
    }
    const shop = def.shop;
    if (shop) choices.push({ label: SHOP_NAMES[shop], go: () => this.openShop(shop, done) });
    if (choices.length === 0) {
      release();
      return;
    }
    // 고르는 동안·상점을 보는 동안은 HUD 패널(가방·미션)이 겹치지 않게 잠근다
    this.hud.setLocked(true);
    this.leaving = true;
    player.setVelocity(0, 0);
    const panel = new Panel(this, 'center');
    panel.add('p', { textContent: `${def.title} ${def.name}: 무엇을 할까?` });
    const row = panel.add('div', { className: 'row' });
    let chosen = false;
    for (const choice of choices) {
      panel.button(
        choice.label,
        () => {
          // 두 번 눌러도 한 번만 (씬 시작·상점 열기)
          if (chosen) return;
          chosen = true;
          panel.root.remove();
          choice.go();
        },
        'primary',
        row,
      );
    }
    panel.button(
      '다음에',
      () => {
        panel.root.remove();
        done();
      },
      '',
      row,
    );
  }

  /** 상점 패널. 닫으면 다시 걸을 수 있다 */
  private openShop(shop: NonNullable<NpcDef['shop']>, release: () => void): void {
    void new ShopPanel(this, shop, SHOP_NAMES[shop], {
      changed: () => void this.hud.load(),
      closed: release,
    }).load();
  }

  private useSpot(kind: SpotKind): void {
    if (kind === 'rest') this.enterScene('Rest');
    else if (kind === 'room') this.enterScene('Dorm');
    else this.openQuestBoard();
  }

  /** 퀘스트 게시판: 보는 동안은 걷지 않고 HUD 패널(가방·미션)도 잠근다. 닫으면 풀린다 */
  private openQuestBoard(): void {
    const player = this.player;
    if (!player || this.leaving) return;
    this.leaving = true;
    player.setVelocity(0, 0);
    this.hud.closePanels();
    this.hud.setLocked(true);
    const generation = this.generation;
    void new QuestPanel(this, {
      changed: () => void this.hud.load(),
      closed: () => {
        if (generation !== this.generation || !this.sys.isActive()) return;
        this.hud.setLocked(false);
        this.leaving = false;
      },
    }).load();
  }

  /** 온실 쉼터 문·기숙사 내 방 문: 들어가면 그 화면 (나오면 이 자리로 돌아온다) */
  private enterScene(key: 'Rest' | 'Dorm'): void {
    const player = this.player;
    if (!player || this.leaving) return;
    this.leaving = true;
    player.setVelocity(0, 0);
    this.hud.closePanels();
    const data = { back: { map: this.def.id, at: { x: player.x, y: player.y } } };
    this.scene.start(key, data satisfies RestData & DormData);
  }

  private drawBubble(x: number, y: number): void {
    this.bubble
      .fillStyle(0xe8e4ff)
      .fillRect(x - 5, y - 6, 10, 6)
      .fillRect(x - 1, y, 2, 2)
      .fillStyle(0x24203f)
      .fillRect(x - 3, y - 4, 1, 1)
      .fillRect(x, y - 4, 1, 1)
      .fillRect(x + 3, y - 4, 1, 1);
  }

  private bindKeys(): void {
    const kb = this.input.keyboard;
    if (!kb) return;
    const K = Phaser.Input.Keyboard.KeyCodes;
    this.keys = {
      up: kb.addKey(K.UP),
      down: kb.addKey(K.DOWN),
      left: kb.addKey(K.LEFT),
      right: kb.addKey(K.RIGHT),
      w: kb.addKey(K.W),
      a: kb.addKey(K.A),
      s: kb.addKey(K.S),
      d: kb.addKey(K.D),
    };
    this.talkKeys = [kb.addKey(K.SPACE), kb.addKey(K.ENTER), kb.addKey(K.E)];
  }

  private showPlaceName(): void {
    this.showNotice(this.def.title);
  }

  /** 화면 위쪽에 잠깐 떴다 사라지는 한 줄 */
  private showNotice(text: string): void {
    const panel = new Panel(this, 'plain place-name');
    panel.add('p', { textContent: text });
    this.time.delayedCall(2200, () => panel.root.classList.add('fade'));
  }

  /** 들판이면 심볼 자리마다 몬스터 심볼을 세운다 (30초 안에 닿았던 것은 숨긴 채로) */
  private spawnSymbols(): void {
    this.symbols = [];
    const encounter = this.def.encounter;
    if (!encounter) return;
    const texture = symbolTexture(this, encounter.element);
    const homes = this.map.markers[encounter.marker] ?? [];
    this.symbols = homes.map((home, i) => {
      const state = createSymbol(home, WANDER, Math.random);
      const sprite = this.add
        .image(state.x, state.y, texture)
        .setOrigin(0.5, (SYMBOL_SIZE - 2) / SYMBOL_SIZE)
        .setVisible(false);
      return { key: `${this.def.id}:${i}`, state, sprite, phase: i * 137 };
    });
  }

  private readonly blocked = (tx: number, ty: number): boolean =>
    this.map.solid[ty]?.[tx] !== false;

  /** 심볼을 움직이고, 플레이어와 닿으면 전투를 시작한다 */
  private updateSymbols(time: number, delta: number): void {
    const now = Date.now();
    for (const s of this.symbols) {
      if (RESPAWN.isHidden(s.key, now)) {
        s.sprite.setVisible(false);
        continue;
      }
      if (!s.sprite.visible) {
        // 처음 나타나거나 30초가 지나 다시 나타날 때는 집에서 시작
        s.state = createSymbol(s.state.home, WANDER, Math.random);
        s.sprite.setVisible(true);
      }
      if (!this.leaving) stepSymbol(s.state, delta, WANDER, this.blocked, Math.random);
      const bob = Math.floor((time + s.phase) / 320) % 2;
      s.sprite.setPosition(Math.round(s.state.x), Math.round(s.state.y) - bob).setDepth(s.state.y);

      if (
        this.player &&
        !this.leaving &&
        !this.dialog.isOpen &&
        time >= this.contactAfter &&
        touches(this.player, s.state, CONTACT_RADIUS)
      ) {
        this.startBattle(s);
        return;
      }
    }
  }

  /** 서버에 '이 들판에서 닿았다'만 알리고, 서버가 정한 전투를 받아 전투 화면으로 간다 */
  private startBattle(symbol: FieldSymbol): void {
    const encounter = this.def.encounter;
    const player = this.player;
    const student = this.student;
    if (!encounter || !player || !student) return;
    this.leaving = true;
    player.setVelocity(0, 0);
    // 응답을 기다리는 동안만 감춘다. 30초 숨김은 전투가 실제로 시작됐을 때만 (실패하면 다음 프레임에 다시 보인다)
    symbol.sprite.setVisible(false);
    const generation = this.generation;
    const stale = () => generation !== this.generation || !this.sys.isActive();

    const back: WorldData = { map: this.def.id, at: { x: player.x, y: player.y } };
    const cam = this.cameras.main;
    const focus = { x: player.x - cam.scrollX, y: player.y - 12 - cam.scrollY };
    battles
      .start(encounter.field)
      .then((battle) => {
        // 응답을 기다리는 동안 다른 씬·다른 맵으로 갔으면 무시
        if (stale()) return;
        RESPAWN.hide(symbol.key, Date.now());
        const go = () => this.scene.start('Battle', { battle, back, student } satisfies BattleData);
        const transition = this.scene.get('Transition') as TransitionScene;
        if (!transition.play(focus, go)) go();
      })
      .catch((error: unknown) => {
        if (stale()) return;
        if (error instanceof ApiError && error.status === 401) {
          this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
          return;
        }
        this.showNotice(error instanceof ApiError ? error.message : '전투를 시작하지 못했습니다');
        this.leaving = false;
        this.contactAfter = this.time.now + CONTACT_GRACE_MS;
      });
  }

  private spawnPlayer(student: Student): void {
    this.student = student;
    const key = playerTexture(this, student.appearance, student.mainElement);
    const tile = markerPoint(this.map, this.arrive);
    const at = this.at ?? {
      x: tile.x * TILE_SIZE + TILE_SIZE / 2,
      y: tile.y * TILE_SIZE + TILE_SIZE - 2,
    };
    const player = this.physics.add.sprite(at.x, at.y, key);
    this.contactAfter = this.time.now + CONTACT_GRACE_MS;
    player.setDisplayOrigin(player.width / 2, PLAYER_HEIGHT - 2);
    // 몸통이 아니라 발밑만 부딪히게 (벽 앞까지 자연스럽게 다가갈 수 있다)
    player.body?.setSize(10, 6);
    player.body?.setOffset(3, PLAYER_HEIGHT - 8);
    player.setCollideWorldBounds(true);
    this.physics.add.collider(player, this.layer);
    this.cameras.main.startFollow(player, true, 1, 1);
    this.player = player;
  }

  /** 발밑 칸이 이동문이면 전환을 시작한다 */
  private checkDoor(): void {
    if (!this.player) return;
    const tx = Math.floor(this.player.x / TILE_SIZE);
    const ty = Math.floor((this.player.y - 1) / TILE_SIZE);
    const link = linkAt(this.links, tx, ty);
    if (!link) return;

    const transition = this.scene.get('Transition') as TransitionScene;
    const cam = this.cameras.main;
    const focus = { x: this.player.x - cam.scrollX, y: this.player.y - 12 - cam.scrollY };
    const started = transition.play(focus, () =>
      this.scene.start('World', { map: link.to, arrive: link.arrive } satisfies WorldData),
    );
    if (started) {
      this.leaving = true;
      this.player.setVelocity(0, 0);
    }
  }
}

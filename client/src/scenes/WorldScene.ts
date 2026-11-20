import Phaser from 'phaser';
import type { Student } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { MAPS, type MapDef, type MapId } from '../data/maps';
import { NPCS, type NpcDef } from '../data/npcs';
import { AMBIENT } from '../fx/ambient';
import { FxLayer } from '../fx/FxLayer';
import { PLAYER_HEIGHT, playerTexture } from '../gfx/playerTexture';
import { ensureTileset } from '../gfx/tileset';
import { DialogBox } from '../ui/dialogBox';
import { Panel } from '../ui/overlay';
import { StatusHud } from '../ui/statusHud';
import { findTalkTarget } from '../world/interaction';
import { linkAt, linkIndex, markerPoint, type LinkIndex } from '../world/links';
import { velocityFor } from '../world/movement';
import { parseMap, type ParsedMap } from '../world/tilemap';
import { TILE_SIZE } from '../world/tiles';
import type { TransitionScene } from './TransitionScene';

const WALK_SPEED = 72; // px/s

export interface WorldData {
  map?: MapId;
  /** 도착 마커 (기본: 맵의 스폰) */
  arrive?: string;
}

type MoveKeys = Record<
  'up' | 'down' | 'left' | 'right' | 'w' | 'a' | 's' | 'd',
  Phaser.Input.Keyboard.Key
>;

/** 걸어 다니는 장소(본관·마을). 이동문을 밟으면 전환 이펙트와 함께 다른 장소로 간다 */
export class WorldScene extends Phaser.Scene {
  private def!: MapDef;
  private arrive = 'spawn';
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
  }

  create(): void {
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
    const target = findTalkTarget({ x: this.player.x, y: this.player.y }, this.npcs, 24);
    this.bubble.clear();
    if (!target) return false;
    this.drawBubble(target.x, target.y - PLAYER_HEIGHT + 2);
    if (pressed) {
      this.dialog.open(`${target.def.title} ${target.def.name}`, target.def.lines);
      return true;
    }
    return false;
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
    const panel = new Panel(this, 'plain place-name');
    panel.add('p', { textContent: this.def.title });
    this.time.delayedCall(2200, () => panel.root.classList.add('fade'));
  }

  private spawnPlayer(student: Student): void {
    const key = playerTexture(this, student.appearance, student.mainElement);
    const at = markerPoint(this.map, this.arrive);
    const player = this.physics.add.sprite(
      at.x * TILE_SIZE + TILE_SIZE / 2,
      at.y * TILE_SIZE + TILE_SIZE - 2,
      key,
    );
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

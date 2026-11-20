import Phaser from 'phaser';
import type { Student } from '../api';
import { HUB_LEGEND, HUB_MAP } from '../data/maps/hub';
import { PLAYER_HEIGHT, playerTexture } from '../gfx/playerTexture';
import { ensureTileset } from '../gfx/tileset';
import { StatusHud } from '../ui/statusHud';
import { velocityFor } from '../world/movement';
import { parseMap, type ParsedMap } from '../world/tilemap';
import { TILE_SIZE } from '../world/tiles';

const WALK_SPEED = 72; // px/s

type MoveKeys = Record<
  'up' | 'down' | 'left' | 'right' | 'w' | 'a' | 's' | 'd',
  Phaser.Input.Keyboard.Key
>;

/** 본관 허브: 타일맵 위를 방향키·WASD로 걸어 다닌다. 이동문·NPC는 M3-2·M3-3 */
export class HubScene extends Phaser.Scene {
  private map!: ParsedMap;
  private layer!: Phaser.Tilemaps.TilemapLayer;
  private player: Phaser.Physics.Arcade.Sprite | null = null;
  private keys: MoveKeys | null = null;
  private hud!: StatusHud;
  private walkTime = 0;

  constructor() {
    super('Hub');
  }

  create(): void {
    this.player = null;
    this.map = parseMap(HUB_MAP, HUB_LEGEND);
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
    if (!(layer instanceof Phaser.Tilemaps.TilemapLayer))
      throw new Error('타일 레이어를 만들 수 없습니다');
    this.layer = layer;
    // 충돌은 타일 번호가 아니라 맵 데이터의 solid로 정한다 (같은 그림이라도 막힘 여부가 다를 수 있어서)
    this.map.solid.forEach((row, y) =>
      row.forEach((blocked, x) => {
        if (blocked) layer.getTileAt(x, y)?.setCollision(true, true, true, true);
      }),
    );

    const width = this.map.width * TILE_SIZE;
    const height = this.map.height * TILE_SIZE;
    this.physics.world.setBounds(0, 0, width, height);
    this.cameras.main.setBounds(0, 0, width, height).setRoundPixels(true);

    const kb = this.input.keyboard;
    if (kb) {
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
    }

    this.hud = new StatusHud(this, (student) => this.spawnPlayer(student));
    void this.hud.load();
  }

  update(time: number, delta: number): void {
    this.hud.update(time);
    if (!this.player || !this.keys) return;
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
  }

  private spawnPlayer(student: Student): void {
    const key = playerTexture(this, student.appearance, student.mainElement);
    const x = this.map.spawn.x * TILE_SIZE + TILE_SIZE / 2;
    const y = this.map.spawn.y * TILE_SIZE + TILE_SIZE - 2;
    const player = this.physics.add.sprite(x, y, key);
    player.setDisplayOrigin(player.width / 2, PLAYER_HEIGHT - 2);
    // 몸통이 아니라 발밑만 부딪히게 (벽 앞까지 자연스럽게 다가갈 수 있다)
    player.body?.setSize(10, 6);
    player.body?.setOffset(3, PLAYER_HEIGHT - 8);
    player.setCollideWorldBounds(true);
    this.physics.add.collider(player, this.layer);
    this.cameras.main.startFollow(player, true, 1, 1);
    this.player = player;
  }
}

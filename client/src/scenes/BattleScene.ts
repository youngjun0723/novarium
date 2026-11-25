// 전투 화면 (docs/03-시스템설계.md §2, docs/06 §1-1). 판정은 서버가 하고, 이 씬은 서버가 돌려준 이벤트를 순서대로 연출한다.
// 응답의 최종 상태에서 이벤트를 되돌려(rewind) 명령 전 화면을 만들고, 이벤트를 하나씩 적용하며 보여 준 뒤 서버 값으로 맞춘다.
import Phaser from 'phaser';
import {
  ApiError,
  battles,
  inventory,
  students,
  type BattleEvent,
  type BattleResponse,
  type BattleUnit,
  type Species,
  type Student,
} from '../api';
import {
  applyEvent,
  commandBody,
  destinationAfter,
  fieldMap,
  menuFor,
  rewind,
  type Command,
  type Menu,
  spellCost,
} from '../battle/view';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { MAPS } from '../data/maps';
import { monsterName } from '../data/monsters';
import { itemName, spellName } from '../data/names';
import { BattleFx, type Spot } from '../fx/battle';
import { FxLayer } from '../fx/FxLayer';
import { PET_SIZE, petTexture } from '../gfx/petTexture';
import { PLAYER_HEIGHT, playerTexture } from '../gfx/playerTexture';
import { PET_NAMES } from '../pet/view';
import { potionChoices } from '../shop/view';
import { SYMBOL_SIZE, symbolTexture } from '../gfx/symbolTexture';
import { Panel } from '../ui/overlay';
import type { TitleData } from './TitleScene';
import type { WorldData } from './WorldScene';

export interface BattleData {
  battle: BattleResponse;
  /** 끝나면 돌아갈 곳 (들판, 닿았던 자리) */
  back: WorldData;
  /** 학생 외형을 그리기 위해 */
  student: Student;
}

const FLOOR_Y = 120;
const ALLY_SPOTS: readonly Spot[] = [
  { x: 64, y: FLOOR_Y },
  { x: 36, y: 112 },
  { x: 36, y: 128 },
];
const ENEMY_SPOTS: Readonly<Record<number, readonly Spot[]>> = {
  1: [{ x: 236, y: FLOOR_Y }],
  2: [
    { x: 218, y: 112 },
    { x: 262, y: 126 },
  ],
  3: [
    { x: 206, y: 108 },
    { x: 244, y: 126 },
    { x: 282, y: 110 },
  ],
};
const MONSTER_SCALE = 2;
const LETTERS = ['A', 'B', 'C'];

export class BattleScene extends Phaser.Scene {
  private battleData!: BattleData;
  private battle!: BattleResponse;
  /** 지금 화면에 보이는 유닛 상태 (이벤트를 하나씩 적용하며 바뀐다) */
  private units: BattleUnit[] = [];
  private sprites = new Map<number, Phaser.GameObjects.Image>();
  private bars!: Phaser.GameObjects.Graphics;
  private fxLayer!: FxLayer;
  private fx!: BattleFx;
  private unitsLine!: HTMLParagraphElement;
  private menu!: HTMLDivElement;
  private log!: HTMLParagraphElement;
  private bottom!: Panel;
  /** 연출 중이거나 응답을 기다리는 중 */
  private busy = false;
  /**
   * 씬이 시작·종료될 때마다 오른다. Phaser는 같은 씬 객체를 다음 전투에서 다시 쓰므로,
   * 비동기 흐름은 시작할 때의 번호를 들고 있다가 달라졌으면 멈춘다 (지난 전투의 늦은 응답이 새 전투를 건드리지 않게)
   */
  private generation = 0;

  private stale(gen: number): boolean {
    return gen !== this.generation;
  }

  constructor() {
    super('Battle');
  }

  init(data: BattleData): void {
    this.battleData = data;
    this.battle = data.battle;
    this.sprites = new Map();
    this.busy = false;
    this.generation++;
  }

  create(): void {
    this.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.generation++);
    this.drawBackground();
    this.fxLayer = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT });
    this.fx = new BattleFx(this.fxLayer);
    this.units = rewind(this.battle.units, this.battle.events);
    this.createSprites();
    this.bars = this.add.graphics().setDepth(900);

    this.bottom = new Panel(this, 'battle');
    this.unitsLine = this.bottom.add('p', { className: 'units' });
    this.menu = this.bottom.add('div', { className: 'menu' });
    this.log = this.bottom.add('p', { className: 'dim' });

    void this.play(this.battle);
  }

  update(_time: number, delta: number): void {
    this.fxLayer.step(delta);
    this.fx.update(delta);
    this.fxLayer.render();
    this.drawBars();
  }

  // ---------- 그리기 ----------

  private drawBackground(): void {
    // 다른 들판에서 닿아 이어진 전투일 수 있으니 서버가 알려 준 전투의 들판을 먼저 본다
    const map = fieldMap(MAPS, this.battle.field)?.id ?? this.battleData.back.map;
    const frost = map === 'frostmist';
    const g = this.add.graphics().setDepth(-100);
    g.fillStyle(frost ? 0x1b2a44 : 0x2a1418).fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
    g.fillStyle(frost ? 0x2d4a6e : 0x4a2219).fillRect(0, 60, GAME_WIDTH, 40);
    g.fillStyle(frost ? 0xcfe6f2 : 0x5a3326).fillRect(0, 100, GAME_WIDTH, GAME_HEIGHT - 100);
    g.fillStyle(frost ? 0xb8d4e6 : 0x4a2a20);
    for (let x = 0; x < GAME_WIDTH; x += 16)
      g.fillRect(x + ((x / 16) % 3) * 3, 104 + ((x / 16) % 4) * 6, 6, 1);
  }

  private spotOf(u: BattleUnit): Spot {
    const same = this.units.filter((v) => v.side === u.side);
    const i = same.findIndex((v) => v.id === u.id);
    if (u.side === 'ALLY') return ALLY_SPOTS[i] ?? ALLY_SPOTS[0];
    const spots = ENEMY_SPOTS[Math.min(3, same.length)] ?? ENEMY_SPOTS[1];
    return spots[i] ?? spots[0];
  }

  /** 스프라이트 머리 위 높이 */
  private heightOf(u: BattleUnit): number {
    return u.kind === 'MONSTER' ? (SYMBOL_SIZE - 2) * MONSTER_SCALE : PLAYER_HEIGHT - 4;
  }

  private createSprites(): void {
    const { student } = this.battleData;
    for (const u of this.units) {
      const p = this.spotOf(u);
      let sprite: Phaser.GameObjects.Image;
      if (u.kind === 'STUDENT') {
        sprite = this.add.image(
          p.x,
          p.y,
          playerTexture(this, student.appearance, student.mainElement),
        );
        sprite.setDisplayOrigin(sprite.width / 2, PLAYER_HEIGHT - 2);
      } else if (u.kind === 'PET') {
        // 전투 응답에는 성장 단계가 없어 아기 모습으로 그린다
        sprite = this.add
          .image(p.x, p.y, petTexture(this, u.code as Species, 'BABY'))
          .setOrigin(0.5, (PET_SIZE - 2) / PET_SIZE);
      } else {
        sprite = this.add
          .image(p.x, p.y, symbolTexture(this, u.element ?? 'FIRE'))
          .setOrigin(0.5, (SYMBOL_SIZE - 2) / SYMBOL_SIZE)
          .setScale(u.kind === 'MONSTER' ? MONSTER_SCALE : 1);
      }
      sprite.setDepth(100 + p.y).setAlpha(u.alive ? 1 : 0);
      this.sprites.set(u.id, sprite);
    }
  }

  /** HP(위)·행동 게이지(발밑) 바와 차례 표시 */
  private drawBars(): void {
    const g = this.bars.clear();
    for (const u of this.units) {
      // 쓰러졌거나 도망쳐 화면에서 사라진 유닛은 바도 그리지 않는다
      if (!u.alive || this.sprites.get(u.id)?.alpha === 0) continue;
      const p = this.spotOf(u);
      const top = p.y - this.heightOf(u) - 5;
      const w = 22;
      const x = Math.round(p.x - w / 2);
      g.fillStyle(0x1a1626).fillRect(x - 1, top - 1, w + 2, 4);
      g.fillStyle(u.side === 'ALLY' ? 0x6ad36a : 0xe0574a);
      g.fillRect(x, top, Math.round((w * u.hp) / u.maxHp), 2);
      // 게이지는 서버의 최종 값만 알 수 있어, 이벤트를 연출하는 동안에는 감춘다
      if (!this.busy) {
        g.fillStyle(0x1a1626).fillRect(x - 1, p.y + 2, w + 2, 3);
        g.fillStyle(0x62c8f4).fillRect(
          x,
          p.y + 3,
          Math.round((w * Math.min(100, u.gauge)) / 100),
          1,
        );
      }
      if (!this.busy && this.battle.actorId === u.id) {
        g.fillStyle(0xffd27a).fillTriangle(p.x - 3, top - 7, p.x + 3, top - 7, p.x, top - 3);
      }
    }
  }

  private name(u: BattleUnit | undefined): string {
    if (!u) return '';
    if (u.kind === 'PET') return PET_NAMES[u.code as Species] ?? u.code;
    if (u.kind !== 'MONSTER') return u.code;
    const enemies = this.units.filter((v) => v.side === 'ENEMY');
    const base = monsterName(u.code);
    return enemies.length > 1 ? `${base} ${LETTERS[enemies.indexOf(u)] ?? ''}` : base;
  }

  private unit(id: number | undefined): BattleUnit | undefined {
    return this.units.find((u) => u.id === id);
  }

  private renderUnits(): void {
    const me = this.units.find((u) => u.kind === 'STUDENT');
    const enemies = this.units
      .filter((u) => u.side === 'ENEMY' && u.alive)
      .map((u) => `${this.name(u)} ${u.hp}/${u.maxHp}`)
      .join(' · ');
    this.unitsLine.textContent = me
      ? `${me.code} HP ${me.hp}/${me.maxHp} MP ${me.mp}/${me.maxMp}   |   ${enemies}`
      : enemies;
  }

  private say(text: string): void {
    this.log.textContent = text;
  }

  // ---------- 연출 ----------

  private wait(ms: number): Promise<void> {
    return new Promise((resolve) => this.time.delayedCall(ms, resolve));
  }

  /** 서버 응답의 이벤트를 순서대로 보여 주고, 끝나면 서버 상태로 맞춘 뒤 메뉴나 결과를 띄운다 */
  private async play(response: BattleResponse): Promise<void> {
    const gen = this.generation;
    this.busy = true;
    this.renderMenu(null);
    this.units = rewind(response.units, response.events);
    this.syncSprites();
    this.renderUnits();
    for (let i = 0; i < response.events.length; i++) {
      if (this.stale(gen)) return;
      await this.show(response.events, i);
    }
    if (this.stale(gen)) return;
    this.battle = response;
    this.units = response.units;
    this.syncSprites();
    // 도망친 학생은 살아 있지만 화면에서는 사라진 채로
    if (response.status === 'FLED') this.hideStudent();
    this.renderUnits();
    this.busy = false;
    if (response.status === 'ONGOING') {
      this.renderMenu(menuFor(response));
      this.say(`${this.name(this.unit(response.actorId))}의 차례`);
    } else {
      void this.showResult(response);
    }
  }

  private hideStudent(): void {
    const me = this.units.find((u) => u.kind === 'STUDENT');
    if (me) this.sprites.get(me.id)?.setAlpha(0);
  }

  private syncSprites(): void {
    for (const u of this.units) this.sprites.get(u.id)?.setAlpha(u.alive ? 1 : 0);
  }

  private async show(events: readonly BattleEvent[], i: number): Promise<void> {
    const e = events[i];
    const actor = this.unit(e.actor);
    const target = this.unit(e.target);
    switch (e.type) {
      case 'SPELL_CAST': {
        const code = e.spellCode ?? '';
        this.say(`${this.name(actor)}의 ${spellName(code)}!`);
        const element =
          actor?.spells.find((s) => s.code === code)?.element ?? actor?.element ?? null;
        if (actor) {
          for (const t of this.spellTargets(events, i)) {
            this.fx.spell(
              code,
              element,
              this.spotOf(actor),
              this.spotOf(t),
              actor.side === 'ENEMY',
            );
          }
        }
        this.units = applyEvent(this.units, e);
        this.renderUnits();
        await this.wait(650);
        return;
      }
      case 'HIT': {
        if (!target) return;
        if (!e.spellCode) {
          this.say(`${this.name(actor)}의 공격!`);
          if (actor) this.lunge(actor);
          this.fx.hit(this.spotOf(target));
        }
        this.units = applyEvent(this.units, e);
        this.popDamage(target, e.damage ?? 0, e.elementPct ?? 100, e.guarded ?? false);
        this.blink(target);
        this.renderUnits();
        await this.wait(e.spellCode ? 350 : 450);
        return;
      }
      case 'DEFEATED': {
        if (!target) return;
        if (target.side === 'ENEMY') this.fx.defeat(this.spotOf(target), target.element);
        this.say(`${this.name(target)} — 쓰러졌다!`);
        this.units = applyEvent(this.units, e);
        const sprite = this.sprites.get(target.id);
        if (sprite) this.tweens.add({ targets: sprite, alpha: 0, duration: 400 });
        this.renderUnits();
        await this.wait(550);
        return;
      }
      case 'ITEM_USED': {
        const healed = [
          e.hpHealed ? `HP +${e.hpHealed}` : '',
          e.mpRestored ? `MP +${e.mpRestored}` : '',
        ]
          .filter(Boolean)
          .join(' · ');
        this.say(
          `${this.name(actor)}의 ${itemName(e.itemCode ?? '')}! ${this.name(target)} ${healed}`,
        );
        if (target) this.fx.heal(this.spotOf(target));
        this.units = applyEvent(this.units, e);
        this.renderUnits();
        await this.wait(650);
        return;
      }
      case 'WAITED':
        this.say(`${this.name(actor)}은 몸을 웅크렸다 (다음 차례까지 받는 피해 절반)`);
        this.units = applyEvent(this.units, e);
        await this.wait(450);
        return;
      case 'FLEE':
        if (e.success && actor) {
          this.say('도망쳤다!');
          this.fx.flee(this.spotOf(actor));
          const sprite = this.sprites.get(actor.id);
          if (sprite) this.tweens.add({ targets: sprite, alpha: 0, duration: 300 });
        } else {
          this.say(`도망치지 못했다… (성공률 ${e.chancePct ?? 0}%)`);
        }
        await this.wait(650);
        return;
      default:
        this.units = applyEvent(this.units, e);
        return;
    }
  }

  /** 마법 바로 뒤에 이어지는 같은 마법의 피격 대상들 (전체 마법은 여럿) */
  private spellTargets(events: readonly BattleEvent[], i: number): BattleUnit[] {
    const cast = events[i];
    const targets: BattleUnit[] = [];
    for (let j = i + 1; j < events.length; j++) {
      const e = events[j];
      if (e.type === 'DEFEATED') continue;
      if (e.type !== 'HIT' || e.spellCode !== cast.spellCode || e.actor !== cast.actor) break;
      const t = this.unit(e.target);
      if (t) targets.push(t);
    }
    return targets;
  }

  private lunge(actor: BattleUnit): void {
    const sprite = this.sprites.get(actor.id);
    if (!sprite) return;
    const dir = actor.side === 'ALLY' ? 1 : -1;
    this.tweens.add({ targets: sprite, x: sprite.x + dir * 8, duration: 90, yoyo: true });
  }

  private blink(target: BattleUnit): void {
    const sprite = this.sprites.get(target.id);
    if (!sprite) return;
    this.tweens.add({ targets: sprite, alpha: 0.3, duration: 60, yoyo: true, repeat: 1 });
  }

  /** 피해 숫자 (상성 약점이면 노랑, 반감이면 회색) */
  private popDamage(
    target: BattleUnit,
    damage: number,
    elementPct: number,
    guarded: boolean,
  ): void {
    const p = this.spotOf(target);
    const color =
      elementPct > 100 ? '#ffd27a' : elementPct < 100 || guarded ? '#a8a4c8' : '#ffffff';
    const text = this.add
      .text(p.x, p.y - this.heightOf(target) - 8, String(damage), {
        fontFamily: 'monospace',
        fontSize: '8px',
        color,
        stroke: '#1a1626',
        strokeThickness: 2,
      })
      .setOrigin(0.5, 1)
      .setDepth(2000);
    this.tweens.add({
      targets: text,
      y: text.y - 12,
      alpha: 0,
      duration: 800,
      ease: 'Cubic.easeOut',
      onComplete: () => text.destroy(),
    });
  }

  // ---------- 메뉴·명령 ----------

  private renderMenu(menu: Menu | null): void {
    this.menu.replaceChildren();
    if (!menu) return;
    const button = (text: string, onClick: () => void, disabled = false) =>
      this.bottom
        .button(text, onClick, disabled ? '' : 'primary', this.menu)
        .toggleAttribute('disabled', disabled);

    button('때리기', () => this.chooseTarget(menu, (target) => ({ action: 'ATTACK', target })));
    for (const { spell, usable } of menu.spells) {
      button(
        `${spellName(spell.code)}${spellCost(spell)}`,
        () =>
          spell.target === 'ALL'
            ? void this.send({ action: 'SPELL', spellCode: spell.code })
            : this.chooseTarget(menu, (target) => ({
                action: 'SPELL',
                spellCode: spell.code,
                target,
              })),
        !usable,
      );
    }
    button('대기', () => void this.send({ action: 'WAIT' }));
    if (menu.canFlee) button('도망', () => void this.send({ action: 'FLEE' }));
    button('아이템', () => void this.chooseItem(menu));
  }

  /** 가방의 물약을 서버에서 읽어 고르게 한다 (개수는 서버 기준, 회복량도 서버 아이템 데이터) */
  private async chooseItem(menu: Menu): Promise<void> {
    const gen = this.generation;
    this.menu.replaceChildren();
    this.say('가방을 뒤적이는 중…');
    const back = () => this.bottom.button('취소', () => this.renderMenu(menu), '', this.menu);
    try {
      const choices = potionChoices(await inventory.list());
      if (this.stale(gen) || this.busy) return;
      this.menu.replaceChildren();
      if (choices.length === 0) {
        this.say('쓸 수 있는 물약이 없다');
        back();
        return;
      }
      this.say('무엇을 쓸까?');
      for (const item of choices) {
        this.bottom.button(
          `${item.name} ×${item.quantity}`,
          () => this.chooseAlly(menu, item.itemCode),
          'primary',
          this.menu,
        );
      }
      back();
    } catch (error) {
      if (this.stale(gen) || this.busy) return;
      if (error instanceof ApiError && error.status === 401) {
        this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
        return;
      }
      this.menu.replaceChildren();
      this.say(error instanceof ApiError ? error.message : '가방을 열지 못했다');
      back();
    }
  }

  /** 물약 대상: 살아 있는 아군 (한 명이면 바로) */
  private chooseAlly(menu: Menu, itemCode: string): void {
    const make = (target: number): Command => ({ action: 'ITEM', itemCode, target });
    if (menu.allies.length === 1) {
      void this.send(make(menu.allies[0].id));
      return;
    }
    this.menu.replaceChildren();
    this.say('누구에게?');
    for (const a of menu.allies) {
      this.bottom.button(this.name(a), () => void this.send(make(a.id)), 'primary', this.menu);
    }
    this.bottom.button('취소', () => this.renderMenu(menu), '', this.menu);
  }

  private chooseTarget(menu: Menu, make: (target: number) => Command): void {
    if (menu.targets.length === 1) {
      void this.send(make(menu.targets[0].id));
      return;
    }
    this.menu.replaceChildren();
    this.say('누구에게?');
    for (const t of menu.targets) {
      this.bottom.button(this.name(t), () => void this.send(make(t.id)), 'primary', this.menu);
    }
    this.bottom.button('취소', () => this.renderMenu(menu), '', this.menu);
  }

  private async send(command: Command): Promise<void> {
    if (this.busy) return;
    const gen = this.generation;
    this.busy = true;
    this.renderMenu(null);
    this.say('…');
    try {
      const response = await battles.command(this.battle.id, commandBody(this.battle, command));
      if (this.stale(gen)) return;
      await this.play(response);
    } catch (error) {
      if (this.stale(gen)) return;
      await this.recover(error);
    }
  }

  /** 명령이 거절되면 서버의 지금 상태를 다시 받아 맞춘다 (409: 이미 처리된 명령·동시 요청) */
  private async recover(error: unknown): Promise<void> {
    const gen = this.generation;
    if (error instanceof ApiError && error.status === 401) {
      this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
      return;
    }
    const message = error instanceof ApiError ? error.message : '서버와 연결이 끊겼습니다';
    try {
      const current = await battles.current();
      if (this.stale(gen)) return;
      if (current.id !== this.battle.id) {
        // 이 전투는 다른 곳에서 끝났고 지금 진행 중인 건 다른 전투다 (다른 탭이 새로 시작) — 엉뚱한 전투를 이어받지 않는다 (M8-2 리뷰)
        await this.showEndedElsewhere(gen);
        return;
      }
      this.battle = current;
      this.units = current.units;
      this.syncSprites();
      this.renderUnits();
      this.busy = false;
      this.renderMenu(menuFor(current));
      this.say(message);
    } catch (again) {
      if (this.stale(gen)) return;
      if (again instanceof ApiError && again.status === 404) {
        // 명령은 서버에서 처리돼 전투가 끝났는데 응답만 못 받은 경우 (또는 다른 탭에서 끝냄)
        await this.showEndedElsewhere(gen);
        return;
      }
      this.busy = false;
      this.renderMenu(menuFor(this.battle));
      this.say(message);
    }
  }

  // ---------- 결과 ----------

  /**
   * 결과 응답을 못 받았지만 전투는 끝났다. 학생 HP로 패배였는지 가늠해 돌아갈 곳을 고른다
   * (보상은 서버에 이미 반영돼 있어 HUD에 보인다)
   */
  private async showEndedElsewhere(gen: number): Promise<void> {
    let lost = false;
    try {
      lost = (await students.me()).hp <= 1;
    } catch {
      // 모르면 들판으로
    }
    if (this.stale(gen)) return;
    this.bottom.root.style.display = 'none';
    const panel = new Panel(this, 'center');
    panel.add('h1', { textContent: '전투가 끝났습니다' });
    panel.add('p', {
      textContent: '결과를 받기 전에 연결이 끊겼어요. 보상은 이미 반영됐습니다.',
      className: 'dim',
    });
    const status = lost ? 'LOST' : 'WON';
    const next = destinationAfter(status, this.battleData.back, MAPS, this.battle.field);
    panel.button('계속', () => this.scene.start('World', next), 'primary');
  }

  private async showResult(result: BattleResponse): Promise<void> {
    const gen = this.generation;
    // .panel의 display:flex가 hidden 속성을 이기므로 style로 숨긴다
    this.bottom.root.style.display = 'none';
    const me = this.units.find((u) => u.kind === 'STUDENT');
    const mySpot = me ? this.spotOf(me) : ALLY_SPOTS[0];
    if (result.status === 'WON') {
      this.fx.victory({ x: GAME_WIDTH / 2, y: FLOOR_Y });
      if ((result.levelsGained ?? 0) > 0) this.fx.levelUp(mySpot);
    }
    await this.wait(result.status === 'WON' ? 900 : 400);
    if (this.stale(gen)) return;

    const panel = new Panel(this, 'center');
    const title = { WON: '승리!', LOST: '쓰러졌다…', FLED: '무사히 도망쳤다', ONGOING: '' }[
      result.status
    ];
    panel.add('h1', { textContent: title });
    if (result.status === 'WON' && result.rewards) {
      const r = result.rewards;
      panel.add('p', { textContent: `경험치 +${r.exp} · 별가루 +${r.stardust}` });
      if (r.items.length) {
        panel.add('p', { textContent: `얻은 것: ${r.items.map(itemName).join(', ')}` });
      }
      if ((result.levelsGained ?? 0) > 0) {
        panel.add('p', { textContent: `레벨 업! (+${result.levelsGained})`, className: 'sub' });
      }
      for (const [species, levels] of Object.entries(result.petLevelsGained ?? {})) {
        if (levels <= 0) continue;
        const petName = PET_NAMES[species as Species] ?? species;
        panel.add('p', { textContent: `${petName} 레벨 업! (+${levels})`, className: 'sub' });
      }
    }
    if (result.status === 'LOST') {
      panel.add('p', { textContent: '마을로 돌아가 숨을 고른다 (HP 1)', className: 'dim' });
    }
    const next = destinationAfter(result.status, this.battleData.back, MAPS, result.field);
    panel.button('계속', () => this.scene.start('World', next), 'primary');
  }
}

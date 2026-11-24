// 동물 돌봄소 (docs/02-세계관.md §2, docs/03-시스템설계.md §6): 알 받기·부화·먹이·쓰다듬기·훈련·전투 동행 편성.
// 규칙과 수치(배고픔·성공 여부·상승량)는 모두 서버가 정한다. 여기서는 보여 주고 버튼을 켜고 끈다.
import Phaser from 'phaser';
import { ApiError, pets, type PetInfo, type PetStat, type Species } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { FxLayer } from '../fx/FxLayer';
import { NurseryFx } from '../fx/nursery';
import { PET_SIZE, petTexture } from '../gfx/petTexture';
import {
  actionsFor,
  adoptable,
  MAX_PARTY,
  PET_NAMES,
  remainingText,
  STAGE_LABEL,
  STAT_LABEL,
  toggleParty,
  TRAIN_ENERGY,
} from '../pet/view';
import { Panel } from '../ui/overlay';
import type { TitleData } from './TitleScene';
import type { WorldData } from './WorldScene';

export interface NurseryData {
  back: WorldData;
}

/** 마당에서 펫이 서는 자리 (오른쪽 HTML 패널과 겹치지 않게 왼쪽, 최대 2마리) */
const SPOTS = [
  { x: 52, y: 120 },
  { x: 104, y: 132 },
] as const;
const PET_SCALE = 2;
const STATS: readonly PetStat[] = ['STR', 'AGI', 'MAG'];

export class NurseryScene extends Phaser.Scene {
  private nurseryData!: NurseryData;
  private panel: Panel | null = null;
  private fxLayer!: FxLayer;
  private fx!: NurseryFx;
  private list: PetInfo[] = [];
  private sprites: Phaser.GameObjects.Image[] = [];
  private busy = false;
  private note = '';
  private noteKind: 'info' | 'error' = 'info';
  /** 펫 id → 그 정보를 받은 순간 (performance.now). 부화 남은 시간은 서버 값을 여기서부터 센다 */
  private received = new Map<number, number>();
  /** 알 id → 부화 버튼 (1초마다 글자만 바꾼다 — 패널을 통째로 다시 그리면 다른 버튼 클릭이 사라진다) */
  private eggButtons = new Map<number, HTMLButtonElement>();
  private foodLeft: number | null = null;
  /** 알 부화 남은 시간을 1초마다 다시 그린다 */
  private lastTick = 0;
  private generation = 0;

  constructor() {
    super('Nursery');
  }

  init(data: NurseryData): void {
    this.nurseryData = data;
    this.panel = null;
    this.list = [];
    this.sprites = [];
    this.busy = false;
    this.note = '';
    this.noteKind = 'info';
    this.received = new Map();
    this.eggButtons = new Map();
    this.foodLeft = null;
    this.generation++;
  }

  create(): void {
    this.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.generation++);
    this.drawYard();
    this.fxLayer = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT });
    this.fx = new NurseryFx(this.fxLayer);
    this.input.keyboard?.once('keydown-ESC', () => this.leave());
    void this.loadPets();
  }

  update(time: number, delta: number): void {
    this.fxLayer.step(delta);
    this.fx.update(delta);
    this.fxLayer.render();
    // 알이 있으면 남은 시간이 줄어드는 것을 보여 준다 (부화 버튼만 갱신)
    if (time - this.lastTick > 250 && this.eggButtons.size > 0) {
      this.lastTick = time;
      this.tickEggs();
    }
  }

  // ---------- 그리기 ----------

  /** 둥지와 울타리가 있는 마당 (코드로 그린 오리지널 배경) */
  private drawYard(): void {
    const g = this.add.graphics().setDepth(-10);
    for (let y = 0; y < GAME_HEIGHT; y += 8) {
      for (let x = 0; x < GAME_WIDTH; x += 8) {
        g.fillStyle((x + y) % 16 === 0 ? 0x3c6b34 : 0x356030).fillRect(x, y, 8, 8);
      }
    }
    // 울타리
    g.fillStyle(0x7a5232).fillRect(0, 40, GAME_WIDTH, 3).fillRect(0, 50, GAME_WIDTH, 3);
    for (let x = 4; x < GAME_WIDTH; x += 16) g.fillStyle(0x5a3a22).fillRect(x, 34, 4, 22);
    // 둥지 (펫 자리마다)
    for (const s of SPOTS) {
      g.fillStyle(0x5a3a22).fillEllipse(s.x, s.y + 2, 36, 10);
      g.fillStyle(0x8a6a3a).fillEllipse(s.x, s.y, 30, 8);
      g.fillStyle(0xc9a35a)
        .fillRect(s.x - 10, s.y - 2, 3, 1)
        .fillRect(s.x + 6, s.y - 1, 4, 1);
    }
  }

  private drawPets(): void {
    for (const s of this.sprites) s.destroy();
    this.sprites = this.list.slice(0, SPOTS.length).map((pet, i) =>
      this.add
        .image(SPOTS[i].x, SPOTS[i].y, petTexture(this, pet.species, pet.stage))
        .setOrigin(0.5, (PET_SIZE - 2) / PET_SIZE)
        .setScale(PET_SCALE),
    );
  }

  private spotOf(pet: PetInfo): { x: number; y: number } {
    const i = Math.max(
      0,
      this.list.findIndex((p) => p.id === pet.id),
    );
    return SPOTS[Math.min(i, SPOTS.length - 1)];
  }

  // ---------- 데이터 ----------

  private async loadPets(): Promise<void> {
    const gen = this.generation;
    try {
      const list = await pets.list();
      if (gen !== this.generation) return;
      this.list = list;
      this.markReceived(list);
      this.drawPets();
      this.render();
    } catch (error) {
      if (gen !== this.generation) return;
      this.fail(error, '돌봄소를 열지 못했어요');
    }
  }

  /** 요청 하나를 보내고 결과로 목록을 갱신한다. 실패하면 이유를 패널에 */
  private async act(work: () => Promise<void>): Promise<void> {
    if (this.busy) return;
    const gen = this.generation;
    this.busy = true;
    this.note = '';
    this.noteKind = 'info';
    this.render();
    try {
      await work();
    } catch (error) {
      if (gen !== this.generation) return;
      this.fail(error, '요청하지 못했어요');
    } finally {
      if (gen === this.generation) {
        this.busy = false;
        this.render();
      }
    }
  }

  private markReceived(list: readonly PetInfo[]): void {
    const now = performance.now();
    for (const p of list) this.received.set(p.id, now);
  }

  private replace(pet: PetInfo): void {
    this.markReceived([pet]);
    this.list = this.list.map((p) => (p.id === pet.id ? pet : p));
    this.drawPets();
  }

  private fail(error: unknown, fallback: string): void {
    if (error instanceof ApiError && error.status === 401) {
      this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
      return;
    }
    this.note = error instanceof ApiError ? error.message : fallback;
    this.noteKind = 'error';
    this.render();
  }

  // ---------- 행동 ----------

  private adopt(species: Species): void {
    void this.act(async () => {
      const pet = await pets.adopt(species);
      this.markReceived([pet]);
      this.list = [...this.list, pet];
      this.drawPets();
      const wait = (pet.secondsToHatch ?? 0) * 1000;
      this.note = `${PET_NAMES[species]}의 알을 받았다! ${remainingText(wait)} 뒤에 부화할 수 있어요`;
    });
  }

  private hatch(pet: PetInfo): void {
    void this.act(async () => {
      const hatched = await pets.hatch(pet.id);
      this.replace(hatched);
      this.fx.hatch(this.spotOf(hatched));
      this.note = `${PET_NAMES[pet.species]}가 태어났다!`;
    });
  }

  private feed(pet: PetInfo): void {
    void this.act(async () => {
      const r = await pets.feed(pet.id);
      this.replace(r.pet);
      this.foodLeft = r.foodLeft ?? null;
      this.fx.heal(this.spotOf(r.pet));
      if (r.grewUp) this.grown(r.pet);
      else this.note = `냠냠! 배고픔 ${r.pet.hunger} · HP 가득`;
    });
  }

  private pat(pet: PetInfo): void {
    void this.act(async () => {
      const r = await pets.pat(pet.id);
      this.replace(r.pet);
      if (r.grewUp) this.grown(r.pet);
      else this.note = `기분이 좋아 보인다 (애정 ${r.pet.affection})`;
    });
  }

  private train(pet: PetInfo, stat: PetStat): void {
    void this.act(async () => {
      const r = await pets.train(pet.id, stat);
      this.replace(r.pet);
      if (!r.success) {
        this.fx.trainFail(this.spotOf(r.pet));
        this.note = `훈련 실패… 기력 ${TRAIN_ENERGY}만 썼다 (남은 기력 ${r.energy})`;
      } else if (r.grewUp) {
        this.grown(r.pet);
      } else {
        this.note = `${STAT_LABEL[stat]} +${r.gained}! (남은 기력 ${r.energy})`;
      }
    });
  }

  private grown(pet: PetInfo): void {
    this.fx.grow(this.spotOf(pet));
    this.note = `${PET_NAMES[pet.species]}가 성체로 자랐다! 스킬이 더 강해진다`;
  }

  private toggle(pet: PetInfo): void {
    const current = this.list.filter((p) => p.inParty).map((p) => p.id);
    const next = toggleParty(current, pet.id);
    if (!next) {
      this.note = `전투에는 최대 ${MAX_PARTY}마리까지 데려갈 수 있어요`;
      this.noteKind = 'error';
      this.render();
      return;
    }
    void this.act(async () => {
      this.list = await pets.setParty(next);
      this.markReceived(this.list);
      this.note = pet.inParty ? '파티에서 뺐다' : '다음 전투부터 함께 싸운다';
    });
  }

  private leave(): void {
    this.scene.start('World', this.nurseryData.back);
  }

  // ---------- 패널 ----------

  /** 패널 하나를 계속 쓴다 (새로 만들면 씬 종료 리스너가 쌓인다) */
  private render(): void {
    if (!this.panel) this.panel = new Panel(this, 'right nursery');
    const panel = this.panel;
    panel.root.replaceChildren();
    this.eggButtons.clear();
    panel.add('p', { className: 'sub', textContent: '동물 돌봄소 · 조교 피핀' });
    if (this.foodLeft !== null) {
      panel.add('p', { className: 'dim', textContent: `펫 먹이 ${this.foodLeft}개` });
    }

    const now = performance.now();
    for (const pet of this.list) this.card(panel, pet, now);

    const canAdopt = adoptable(this.list);
    if (canAdopt.length > 0) {
      const row = panel.add('div', { className: 'row' });
      for (const species of canAdopt) {
        const b = panel.button(
          `${PET_NAMES[species]} 알 받기`,
          () => this.adopt(species),
          'small',
          row,
        );
        b.disabled = this.busy;
      }
    }

    const note = panel.add('p', { className: 'message', textContent: this.note });
    note.dataset['kind'] = this.noteKind;
    panel.button('돌아가기 (ESC)', () => this.leave(), 'small');
  }

  /** 부화 버튼 글자·활성만 바꾼다 */
  private tickEggs(): void {
    const now = performance.now();
    for (const [id, button] of this.eggButtons) {
      const pet = this.list.find((p) => p.id === id);
      if (!pet) continue;
      const a = actionsFor(pet, now, this.received.get(id) ?? now);
      const ready = a.hatch === 'ready';
      const label = ready ? '부화시키기' : `부화까지 ${remainingText(a.hatchInMs)}`;
      if (button.textContent !== label) button.textContent = label;
      button.disabled = this.busy || !ready;
    }
  }

  private card(panel: Panel, pet: PetInfo, now: number): void {
    const a = actionsFor(pet, now, this.received.get(pet.id) ?? now);
    const box = panel.add('div', { className: 'pet-card' });
    const level = pet.stage === 'EGG' ? '' : ` Lv${pet.level}`;
    panel.add(
      'p',
      {
        textContent: `${PET_NAMES[pet.species]} · ${STAGE_LABEL[pet.stage]}${level}${pet.inParty ? ' · 동행' : ''}`,
      },
      box,
    );
    if (pet.stage === 'EGG') {
      const ready = a.hatch === 'ready';
      const b = panel.button(
        ready ? '부화시키기' : `부화까지 ${remainingText(a.hatchInMs)}`,
        () => this.hatch(pet),
        'small primary',
        box,
      );
      b.disabled = this.busy || !ready;
      this.eggButtons.set(pet.id, b);
      return;
    }
    panel.add(
      'p',
      {
        className: 'dim',
        textContent: `HP ${pet.hp}/${pet.stats.maxHp} · 배고픔 ${pet.hunger} · 애정 ${pet.affection}`,
      },
      box,
    );
    panel.add(
      'p',
      { className: 'dim', textContent: `힘 ${pet.str} · 민첩 ${pet.agi} · 마력 ${pet.mag}` },
      box,
    );
    const care = panel.add('div', { className: 'row' }, box);
    const feed = panel.button('먹이', () => this.feed(pet), 'small', care);
    feed.disabled = this.busy || !a.feed;
    const pat = panel.button(`쓰다듬기 (${pet.patsLeft})`, () => this.pat(pet), 'small', care);
    pat.disabled = this.busy || !a.pat;
    const party = panel.button(
      pet.inParty ? '동행 해제' : '동행',
      () => this.toggle(pet),
      'small',
      care,
    );
    party.disabled = this.busy || !a.party;

    const train = panel.add('div', { className: 'row' }, box);
    for (const stat of STATS) {
      const b = panel.button(
        `${STAT_LABEL[stat]} 훈련`,
        () => this.train(pet, stat),
        'small',
        train,
      );
      b.disabled = this.busy || !a.train;
      b.title = `기력 ${TRAIN_ENERGY}`;
    }
  }
}

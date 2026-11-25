package com.novarium.pet.service;

import com.novarium.common.event.GameEvent.PetFed;
import com.novarium.common.event.GameEvent.PetHatched;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.DataIntegrity;
import com.novarium.common.exception.ErrorCode;
import com.novarium.common.random.RandomProvider;
import com.novarium.inventory.service.InventoryService;
import com.novarium.pet.config.PetBalance;
import com.novarium.pet.domain.Pet;
import com.novarium.pet.domain.PetRule;
import com.novarium.pet.domain.PetStat;
import com.novarium.pet.domain.PetTraining;
import com.novarium.pet.domain.Species;
import com.novarium.pet.dto.PetDtos.CareResponse;
import com.novarium.pet.dto.PetDtos.PetResponse;
import com.novarium.pet.dto.PetDtos.TrainResponse;
import com.novarium.pet.repository.PetRepository;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.EnergyRule;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 펫 돌봄 (docs/03 §6). 규칙은 Pet 엔티티가, 여기서는 소유자 확인·재료(먹이·기력) 차감·이벤트를 한 트랜잭션으로 묶는다.
 *
 * <p>남의 펫은 '없음'과 같은 404 (존재 여부를 알려 주지 않는다).
 */
@Service
public class PetService {

  /** 먹이 아이템 (MVP 1종). 상점은 M7-1 */
  static final String FOOD = "PET_FOOD";

  private final StudentRepository studentRepository;
  private final PetRepository petRepository;
  private final InventoryService inventoryService;
  private final RandomProvider random;
  private final ApplicationEventPublisher publisher;
  private final PetRule rule;
  private final EnergyRule energyRule;
  private final Clock clock;
  private final OngoingBattles ongoingBattles;
  private final EntityManager entityManager;

  public PetService(
      StudentRepository studentRepository,
      PetRepository petRepository,
      InventoryService inventoryService,
      RandomProvider random,
      ApplicationEventPublisher publisher,
      PetBalance petBalance,
      StudentBalance studentBalance,
      Clock clock,
      OngoingBattles ongoingBattles,
      EntityManager entityManager) {
    this.studentRepository = studentRepository;
    this.petRepository = petRepository;
    this.inventoryService = inventoryService;
    this.random = random;
    this.publisher = publisher;
    this.rule = petBalance.pet();
    this.energyRule = studentBalance.energyRule();
    this.clock = clock;
    this.ongoingBattles = ongoingBattles;
    this.entityManager = entityManager;
  }

  @Transactional(readOnly = true)
  public List<PetResponse> list(Long accountId) {
    Student student = student(accountId);
    Instant now = clock.instant();
    return petRepository.findByStudentIdOrderById(student.getId()).stream()
        .map(p -> PetResponse.of(p, now, rule))
        .toList();
  }

  /** 돌봄소에서 알을 받는다: 종마다 1마리, 학생당 최대 maxPets (사용자 결정 2026-11-24: 무료) */
  @Transactional
  public PetResponse adopt(Long accountId, Species species) {
    Student student = student(accountId);
    List<Pet> owned = petRepository.findByStudentIdOrderById(student.getId());
    if (owned.stream().anyMatch(p -> p.getSpecies() == species)) {
      throw new BusinessException(ErrorCode.PET_SPECIES_OWNED);
    }
    if (owned.size() >= rule.maxPets()) throw new BusinessException(ErrorCode.PET_LIMIT);

    Instant now = clock.instant();
    Pet pet = Pet.adopt(student.getId(), species, now, rule);
    try {
      // 같은 종 입양 두 개가 동시에 '아직 없음'을 통과하면 UNIQUE(student_id, species)가 막는다
      petRepository.saveAndFlush(pet);
    } catch (DataIntegrityViolationException e) {
      if (DataIntegrity.violates(e, "uk_pet_student_species")) {
        throw new BusinessException(ErrorCode.PET_SPECIES_OWNED);
      }
      throw e;
    }
    return PetResponse.of(pet, now, rule);
  }

  /** 부화 → PetHatched (미션 "첫 펫"이 같은 트랜잭션에서 오른다) */
  @Transactional
  public PetResponse hatch(Long accountId, Long petId) {
    Student student = student(accountId);
    Pet pet = pet(student, petId);
    Instant now = clock.instant();
    pet.hatch(now, rule);
    publisher.publishEvent(new PetHatched(student.getId()));
    return PetResponse.of(pet, now, rule);
  }

  /**
   * 먹이 1개를 쓴다. 펫 규칙(알이면 거부)을 먼저 적용하고, 먹이가 없으면 전부 롤백.
   *
   * <p>전투가 진행 중이면 409: 먹이는 HP를 채우는데 전투가 끝날 때 전투 쪽 HP로 덮어써져 먹이만 사라진다 (M8-2 리뷰, 쉼터·물약과 같은 규칙)
   */
  @Transactional
  public CareResponse feed(Long accountId, Long petId) {
    Student student = student(accountId);
    Pet pet = pet(student, petId);
    if (ongoingBattles.exists(student.getId())) {
      throw new BusinessException(ErrorCode.BATTLE_ALREADY_ONGOING);
    }
    // 위 확인과 커밋 사이에 다른 탭에서 전투가 시작될 수 있다. 먹이는 학생 행을 안 바꾸므로 학생 version을 강제로 올린다 — 전투 시작도 같은 행의
    // version을 올리므로 겹치면 늦은 쪽이 낙관적 락 충돌(409)로 실패한다 (M7-3a 쉼터와 같은 방법, M8-3 리뷰)
    entityManager.lock(student, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    Instant now = clock.instant();
    boolean grewUp = pet.feed(now, rule);
    int left = inventoryService.remove(student.getId(), FOOD, 1);
    // 먹이를 실제로 쓴 뒤에만 (일일 퀘스트 M7-4a). 같은 트랜잭션이라 뒤에서 실패하면 진행도도 롤백
    publisher.publishEvent(new PetFed(student.getId()));
    return new CareResponse(PetResponse.of(pet, now, rule), grewUp, left);
  }

  @Transactional
  public CareResponse pat(Long accountId, Long petId) {
    Student student = student(accountId);
    Pet pet = pet(student, petId);
    Instant now = clock.instant();
    boolean grewUp = pet.pat(now, rule);
    return new CareResponse(PetResponse.of(pet, now, rule), grewUp, null);
  }

  /** 훈련: 펫 조건 확인 → 학생 기력 차감 → 성공 판정(RandomProvider). 실패해도 기력은 쓴다 */
  @Transactional
  public TrainResponse train(Long accountId, Long petId, PetStat stat) {
    Student student = student(accountId);
    Pet pet = pet(student, petId);
    // 훈련 성공도 HP를 채우는데 전투가 끝날 때 덮어써진다 → 먹이와 같은 규칙 (M8-3 리뷰). 기력을 쓰므로 학생 version은 저절로 오른다
    if (ongoingBattles.exists(student.getId())) {
      throw new BusinessException(ErrorCode.BATTLE_ALREADY_ONGOING);
    }
    Instant now = clock.instant();
    pet.checkTrainable(now, rule);
    student.spendEnergy(rule.trainEnergy(), now, energyRule);
    PetTraining result = pet.train(stat, now, rule, random);
    return new TrainResponse(
        PetResponse.of(pet, now, rule),
        result.success(),
        result.stat(),
        result.gained(),
        result.grewUp(),
        student.energyAt(now, energyRule));
  }

  /**
   * 전투 동행 편성 (docs/03 §6.4). 보낸 목록으로 통째로 바꾼다: 최대 maxParty마리, 중복 없이, 부화한 내 펫만. 남의 펫은 404.
   *
   * <p>진행 중인 전투에는 영향이 없다 (다음 전투부터).
   */
  @Transactional
  public List<PetResponse> setParty(Long accountId, List<Long> petIds) {
    Student student = student(accountId);
    if (petIds.size() > rule.maxParty() || new HashSet<>(petIds).size() != petIds.size()) {
      throw new BusinessException(ErrorCode.PET_PARTY_INVALID);
    }
    List<Pet> owned = petRepository.findByStudentIdOrderById(student.getId());
    Set<Long> ownedIds = owned.stream().map(Pet::getId).collect(Collectors.toSet());
    if (!ownedIds.containsAll(petIds)) throw new BusinessException(ErrorCode.PET_NOT_FOUND);
    Instant now = clock.instant();
    for (Pet pet : owned) {
      boolean chosen = petIds.contains(pet.getId());
      if (chosen && !pet.isHatched()) throw new BusinessException(ErrorCode.PET_NOT_HATCHED);
      pet.setInParty(chosen);
    }
    return owned.stream().map(p -> PetResponse.of(p, now, rule)).toList();
  }

  private Pet pet(Student student, Long petId) {
    return petRepository
        .findById(petId)
        .filter(p -> p.isOwnedBy(student.getId()))
        .orElseThrow(() -> new BusinessException(ErrorCode.PET_NOT_FOUND));
  }

  private Student student(Long accountId) {
    return studentRepository
        .findByAccountId(accountId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }
}

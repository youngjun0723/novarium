package com.novarium.quest.service;

import com.novarium.common.event.GameEvent;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.quest.config.QuestBalance;
import com.novarium.quest.domain.DailyQuest;
import com.novarium.quest.domain.DailyQuests;
import com.novarium.quest.domain.QuestType;
import com.novarium.quest.dto.QuestDtos.ClaimResponse;
import com.novarium.quest.dto.QuestDtos.DailyResponse;
import com.novarium.quest.dto.QuestDtos.QuestView;
import com.novarium.quest.dto.QuestDtos.Reward;
import com.novarium.quest.repository.DailyQuestRepository;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 일일 퀘스트 (docs/03 §9.2). 진행도는 도메인 이벤트로 센다 (전투 승리·수업·펫 먹이·쉼터 휴식) — 발행하는 쪽은 퀘스트를 모른다.
 *
 * <p>하루(04시 KST)가 바뀌면 (학생, 날짜) 시드로 새 3개가 정해진다. 배치 리셋은 없다.
 */
@Service
public class QuestService {

  private final DailyQuestRepository quests;
  private final StudentRepository studentRepository;
  private final QuestBalance balance;
  private final int maxStardust;
  private final Clock clock;

  public QuestService(
      DailyQuestRepository quests,
      StudentRepository studentRepository,
      QuestBalance balance,
      StudentBalance studentBalance,
      Clock clock) {
    this.quests = quests;
    this.studentRepository = studentRepository;
    this.balance = balance;
    this.maxStardust = studentBalance.maxStardust();
    this.clock = clock;
  }

  /** 오늘의 퀘스트. 행이 없으면 만든다(진행도 0) — 그래야 id로 받을 수 있다. 여러 번 불러도 결과가 같다 */
  @Transactional
  public DailyResponse daily(Long accountId) {
    Student student = student(accountId);
    LocalDate today = balance.dayOf(clock.instant());
    List<QuestType> types = DailyQuests.pick(student.getId(), today, balance.perDay());
    for (QuestType t : types) {
      quests.upsertProgress(student.getId(), today, t.name(), balance.target(t), 0, 0);
    }
    List<QuestView> views =
        quests.findByStudentIdAndQuestDate(student.getId(), today).stream()
            .filter(q -> types.contains(q.getType()))
            .sorted(Comparator.comparing(DailyQuest::getType))
            .map(QuestView::of)
            .toList();
    boolean allClaimed =
        views.size() == types.size() && views.stream().allMatch(QuestView::claimed);
    return new DailyResponse(
        today,
        views,
        new Reward(balance.rewardStardust(), balance.rewardCredits()),
        balance.bonusStardust(),
        allClaimed);
  }

  /**
   * 보상 받기: 내 것 → 오늘 것 → 안 받음 → 완료 순으로 확인하고, 받음 표시는 조건부 UPDATE(같은 퀘스트 동시 수령은 한 번만).
   *
   * <p>학생 행을 <b>먼저</b> 잠근다 (SELECT … FOR UPDATE). 전투 보상 등은 학생 행을 바꾼 뒤 같은 퀘스트 행을 upsert하므로, 받기가 퀘스트
   * 행부터 잡으면 서로를 기다리는 교착이 난다 (리뷰 지적). 순서를 학생 → 퀘스트로 맞추고, 덕분에 같은 학생의 받기끼리도 차례로 처리돼 '그날 모두 받았나'(보너스)
   * 판정이 엇갈리지 않는다.
   */
  @Transactional
  public ClaimResponse claim(Long accountId, Long questId) {
    Student student =
        studentRepository
            .findByAccountIdForUpdate(accountId)
            .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
    DailyQuest quest =
        quests
            .findById(questId)
            .filter(q -> q.getStudentId().equals(student.getId()))
            .orElseThrow(() -> new BusinessException(ErrorCode.QUEST_NOT_FOUND));
    Instant now = clock.instant();
    LocalDate today = balance.dayOf(now);
    if (!quest.getQuestDate().equals(today)) throw new BusinessException(ErrorCode.QUEST_EXPIRED);
    if (quest.isClaimed()) throw new BusinessException(ErrorCode.QUEST_ALREADY_CLAIMED);
    if (!quest.isCompleted()) throw new BusinessException(ErrorCode.QUEST_NOT_COMPLETED);
    if (quests.markClaimed(quest.getId(), now) == 0) {
      throw new BusinessException(ErrorCode.QUEST_ALREADY_CLAIMED);
    }

    int bonus =
        quests.countClaimed(student.getId(), today) == balance.perDay()
            ? balance.bonusStardust()
            : 0;
    student.gainStardust(balance.rewardStardust() + bonus, maxStardust);
    student.gainCredits(balance.rewardCredits());
    QuestView view =
        new QuestView(quest.getId(), quest.getType(), quest.getTarget(), quest.getProgress(), true);
    return new ClaimResponse(view, student.getStardust(), student.getCredits(), bonus);
  }

  /**
   * 오늘의 퀘스트에 맞는 이벤트면 진행도 +1. 발행한 트랜잭션 안에서 동기로 돈다 — 전투 보상이 롤백되면 진행도도 함께 롤백 (미션 리스너와 같음, docs/03
   * §9.1). 목록을 열기 전의 이벤트도 센다 (행이 없으면 upsert가 만든다).
   */
  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void on(GameEvent event) {
    LocalDate today = balance.dayOf(clock.instant());
    for (QuestType t : DailyQuests.pick(event.studentId(), today, balance.perDay())) {
      if (t.counts(event)) {
        quests.upsertProgress(event.studentId(), today, t.name(), balance.target(t), 1, 1);
      }
    }
  }

  private Student student(Long accountId) {
    return studentRepository
        .findByAccountId(accountId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }
}

package com.novarium.npc.service;

import com.novarium.common.event.GameEvent.NpcTalked;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.npc.domain.Npc;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** NPC 대화 기록. 대화 자체는 클라이언트가 보여 주고, 서버는 "대화했다"는 사실만 이벤트로 알린다 */
@Service
public class NpcService {

  private final StudentRepository studentRepository;
  private final ApplicationEventPublisher events;

  public NpcService(StudentRepository studentRepository, ApplicationEventPublisher events) {
    this.studentRepository = studentRepository;
    this.events = events;
  }

  @Transactional
  public void talk(Long accountId, String npcCode) {
    Npc npc =
        Npc.fromCode(npcCode).orElseThrow(() -> new BusinessException(ErrorCode.NPC_NOT_FOUND));
    Student student =
        studentRepository
            .findByAccountId(accountId)
            .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
    events.publishEvent(new NpcTalked(student.getId(), npc.code()));
  }
}

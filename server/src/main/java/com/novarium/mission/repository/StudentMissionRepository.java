package com.novarium.mission.repository;

import com.novarium.mission.domain.StudentMission;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentMissionRepository
    extends JpaRepository<StudentMission, StudentMission.Key> {

  List<StudentMission> findByStudentId(Long studentId);

  List<StudentMission> findByStudentIdAndState(Long studentId, StudentMission.State state);
}

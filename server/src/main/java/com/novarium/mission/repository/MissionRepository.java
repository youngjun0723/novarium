package com.novarium.mission.repository;

import com.novarium.mission.domain.Mission;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MissionRepository extends JpaRepository<Mission, String> {

  List<Mission> findAllByOrderBySeq();
}

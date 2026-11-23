package com.novarium.magic.repository;

import com.novarium.magic.domain.SpellProgress;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpellProgressRepository extends JpaRepository<SpellProgress, SpellProgress.Key> {

  List<SpellProgress> findByStudentId(Long studentId);
}

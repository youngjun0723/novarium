package com.novarium.battle.repository;

import com.novarium.battle.domain.Monster;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonsterRepository extends JpaRepository<Monster, String> {}

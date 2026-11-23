package com.novarium.battle.repository;

import com.novarium.battle.domain.SpellDefinition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpellDefinitionRepository extends JpaRepository<SpellDefinition, String> {}

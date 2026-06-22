package com.example.novel.repository;

import com.example.novel.domain.CharacterState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CharacterStateRepository extends JpaRepository<CharacterState, Long> {
    List<CharacterState> findByProjectIdOrderByCreatedAtDesc(Long projectId);

    List<CharacterState> findByProjectIdAndCharacterIdOrderByCreatedAtDesc(Long projectId, Long characterId);

    Optional<CharacterState> findFirstByProjectIdAndCharacterIdOrderByCreatedAtDesc(Long projectId, Long characterId);

    List<CharacterState> findByCharacterIdOrderByChapterNoDesc(Long characterId);
    void deleteByProjectId(Long projectId);
    void deleteByCharacterId(Long characterId);
}

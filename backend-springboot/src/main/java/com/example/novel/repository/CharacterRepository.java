package com.example.novel.repository;

import com.example.novel.domain.Character;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CharacterRepository extends JpaRepository<Character, Long> {
    List<Character> findByProjectId(Long projectId);

    List<Character> findByProjectIdOrderByNameAsc(Long projectId);
    void deleteByProjectId(Long projectId);
}

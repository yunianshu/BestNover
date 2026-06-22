package com.example.novel.repository;

import com.example.novel.domain.ForbiddenPhrase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ForbiddenPhraseRepository extends JpaRepository<ForbiddenPhrase, Long> {
    List<ForbiddenPhrase> findByProjectIdAndEnabledTrue(Long projectId);
    void deleteByProjectId(Long projectId);
}

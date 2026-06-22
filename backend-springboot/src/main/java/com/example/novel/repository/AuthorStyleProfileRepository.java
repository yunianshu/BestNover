package com.example.novel.repository;

import com.example.novel.domain.AuthorStyleProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AuthorStyleProfileRepository extends JpaRepository<AuthorStyleProfile, Long> {
    Optional<AuthorStyleProfile> findFirstByProjectIdOrderByCreatedAtDesc(Long projectId);
    void deleteByProjectId(Long projectId);
}

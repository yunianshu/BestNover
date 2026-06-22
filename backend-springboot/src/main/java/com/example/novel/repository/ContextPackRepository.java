package com.example.novel.repository;

import com.example.novel.domain.ContextPack;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContextPackRepository extends JpaRepository<ContextPack, Long> {
    List<ContextPack> findByProjectIdOrderByCreatedAtDesc(Long projectId);
    void deleteByProjectId(Long projectId);
}

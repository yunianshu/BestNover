package com.example.novel.repository;

import com.example.novel.domain.Bible;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BibleRepository extends JpaRepository<Bible, Long> {
    List<Bible> findByProjectIdOrderByPriorityDesc(Long projectId);
    List<Bible> findByProjectIdAndIsLockedTrueOrderByPriorityDesc(Long projectId);
    void deleteByProjectId(Long projectId);
}

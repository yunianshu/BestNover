package com.example.novel.repository;

import com.example.novel.domain.ContextPackItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContextPackItemRepository extends JpaRepository<ContextPackItem, Long> {
    List<ContextPackItem> findByContextPackIdOrderByPriorityDesc(Long contextPackId);
    void deleteByContextPackId(Long contextPackId);
    void deleteByContextPackIdIn(List<Long> contextPackIds);
}

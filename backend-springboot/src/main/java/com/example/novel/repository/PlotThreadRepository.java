package com.example.novel.repository;

import com.example.novel.domain.PlotThread;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlotThreadRepository extends JpaRepository<PlotThread, Long> {
    List<PlotThread> findByProjectId(Long projectId);

    List<PlotThread> findByProjectIdOrderByStartChapterNoAsc(Long projectId);
    void deleteByProjectId(Long projectId);
}

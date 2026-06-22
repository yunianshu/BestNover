package com.example.novel.repository;

import com.example.novel.domain.Task;
import com.example.novel.enums.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByProjectIdOrderByCreatedAtDesc(Long projectId);
    List<Task> findByProjectIdAndStatusNot(Long projectId, TaskStatus status);
    void deleteByProjectId(Long projectId);
}

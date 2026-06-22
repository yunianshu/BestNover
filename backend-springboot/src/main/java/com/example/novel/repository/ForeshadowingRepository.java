package com.example.novel.repository;

import com.example.novel.domain.Foreshadowing;
import com.example.novel.enums.ForeshadowingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ForeshadowingRepository extends JpaRepository<Foreshadowing, Long> {
    List<Foreshadowing> findByProjectId(Long projectId);

    List<Foreshadowing> findByProjectIdOrderByCodeAsc(Long projectId);

    List<Foreshadowing> findByProjectIdAndCurrentStatusNot(Long projectId, ForeshadowingStatus status);

    Optional<Foreshadowing> findByProjectIdAndCode(Long projectId, String code);
    void deleteByProjectId(Long projectId);
}

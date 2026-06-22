package com.example.novel.service;

import com.example.novel.domain.ForbiddenPhrase;
import com.example.novel.repository.ForbiddenPhraseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ForbiddenPhraseService {

    private final ForbiddenPhraseRepository forbiddenPhraseRepository;

    @Transactional(readOnly = true)
    public List<ForbiddenPhrase> listByProject(Long projectId) {
        return forbiddenPhraseRepository.findByProjectIdAndEnabledTrue(projectId);
    }
}

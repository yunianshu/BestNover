package com.example.novel.service;

import com.example.novel.domain.AuthorStyleProfile;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.AuthorStyleProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthorStyleProfileService {

    private final AuthorStyleProfileRepository authorStyleProfileRepository;

    @Transactional(readOnly = true)
    public Optional<AuthorStyleProfile> getByProject(Long projectId) {
        return authorStyleProfileRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId);
    }

    @Transactional
    public AuthorStyleProfile saveOrUpdate(Long projectId, AuthorStyleProfile profile) {
        AuthorStyleProfile existing = authorStyleProfileRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId).orElse(null);
        if (existing != null) {
            existing.setStyleName(profile.getStyleName());
            existing.setDescription(profile.getDescription());
            existing.setSentenceRhythm(profile.getSentenceRhythm());
            existing.setDialogueStyle(profile.getDialogueStyle());
            existing.setNarrationStyle(profile.getNarrationStyle());
            existing.setEmotionStyle(profile.getEmotionStyle());
            existing.setActionStyle(profile.getActionStyle());
            existing.setPreferredPatterns(profile.getPreferredPatterns());
            existing.setForbiddenPatterns(profile.getForbiddenPatterns());
            existing.setGoodSamples(profile.getGoodSamples());
            existing.setBadSamples(profile.getBadSamples());
            return authorStyleProfileRepository.save(existing);
        }
        profile.setProjectId(projectId);
        return authorStyleProfileRepository.save(profile);
    }

    @Transactional(readOnly = true)
    public AuthorStyleProfile requireByProject(Long projectId) {
        return authorStyleProfileRepository.findFirstByProjectIdOrderByCreatedAtDesc(projectId)
            .orElseThrow(() -> new NotFoundException("AuthorStyleProfile not found for project: " + projectId));
    }
}

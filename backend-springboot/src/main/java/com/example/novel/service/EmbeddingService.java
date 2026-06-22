package com.example.novel.service;

import com.example.novel.domain.Chapter;
import com.example.novel.domain.Embedding;
import com.example.novel.repository.ChapterRepository;
import com.example.novel.repository.EmbeddingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmbeddingService {

    private final EmbeddingRepository embeddingRepository;
    private final ChapterRepository chapterRepository;

    @Transactional
    public Embedding buildForChapter(Long chapterId) {
        Chapter chapter = chapterRepository.findById(chapterId).orElse(null);
        if (chapter == null) return null;

        String chunkText = chapter.getSummary() != null ? chapter.getSummary()
            : (chapter.getContent() != null ? chapter.getContent().substring(0, Math.min(500, chapter.getContent().length())) : "");

        Embedding embedding = new Embedding();
        embedding.setProjectId(chapter.getProjectId());
        embedding.setTargetType("chapter");
        embedding.setTargetId(chapterId);
        embedding.setChunkText(chunkText);
        embedding.setEmbedding(pseudoVector(chunkText));
        embedding.setMetadata("{\"chapterNo\":" + chapter.getChapterNo() + "}");
        return embeddingRepository.save(embedding);
    }

    @Transactional
    public Embedding saveEmbedding(Long projectId, String targetType, Long targetId, String chunkText, float[] vector, String metadata) {
        Embedding embedding = new Embedding();
        embedding.setProjectId(projectId);
        embedding.setTargetType(targetType);
        embedding.setTargetId(targetId);
        embedding.setChunkText(chunkText);
        embedding.setEmbedding(vector != null ? vector : pseudoVector(chunkText));
        embedding.setMetadata(metadata);
        return embeddingRepository.save(embedding);
    }

    private float[] pseudoVector(String text) {
        float[] v = new float[1536];
        if (text == null) return v;
        byte[] bytes = text.getBytes();
        for (int i = 0; i < Math.min(bytes.length, 1536); i++) {
            v[i] = bytes[i] / 255.0f;
        }
        return v;
    }
}

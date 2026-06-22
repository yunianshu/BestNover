package com.example.novel.service;

import com.example.novel.dto.SearchHit;
import com.example.novel.dto.SearchRequest;
import com.example.novel.dto.SearchResponse;
import com.example.novel.repository.ChapterRepository;
import com.example.novel.repository.CharacterRepository;
import com.example.novel.repository.EmbeddingRepository;
import com.example.novel.repository.ForeshadowingRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SearchService {

    private final ChapterRepository chapterRepository;
    private final ForeshadowingRepository foreshadowingRepository;
    private final CharacterRepository characterRepository;
    private final EmbeddingRepository embeddingRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    public SearchResponse fulltext(Long projectId, SearchRequest request) {
        String query = request.getQuery() != null ? request.getQuery() : "";
        int limit = request.getLimit() != null ? request.getLimit() : 10;

        List<SearchHit> hits = new ArrayList<>();
        chapterRepository.findByProjectIdOrderByChapterNoAsc(projectId).forEach(c -> {
            if ((c.getTitle() != null && c.getTitle().contains(query)) ||
                (c.getContent() != null && c.getContent().contains(query)) ||
                (c.getSummary() != null && c.getSummary().contains(query))) {
                SearchHit hit = new SearchHit();
                hit.setTargetType("chapter");
                hit.setTargetId(c.getId());
                hit.setTitle(c.getTitle());
                hit.setText(c.getSummary() != null ? c.getSummary() : c.getContent());
                hit.setScore(1.0);
                hits.add(hit);
            }
        });

        foreshadowingRepository.findByProjectId(projectId).forEach(f -> {
            if ((f.getTitle() != null && f.getTitle().contains(query)) ||
                (f.getNotes() != null && f.getNotes().contains(query))) {
                SearchHit hit = new SearchHit();
                hit.setTargetType("foreshadowing");
                hit.setTargetId(f.getId());
                hit.setTitle(f.getCode() + " " + f.getTitle());
                hit.setText(f.getNotes());
                hit.setScore(1.0);
                hits.add(hit);
            }
        });

        characterRepository.findByProjectId(projectId).forEach(c -> {
            if ((c.getName() != null && c.getName().contains(query)) ||
                (c.getDescription() != null && c.getDescription().contains(query))) {
                SearchHit hit = new SearchHit();
                hit.setTargetType("character");
                hit.setTargetId(c.getId());
                hit.setTitle(c.getName());
                hit.setText(c.getDescription());
                hit.setScore(1.0);
                hits.add(hit);
            }
        });

        SearchResponse response = new SearchResponse();
        response.setType("fulltext");
        response.setQuery(query);
        response.setResults(hits.size() > limit ? hits.subList(0, limit) : hits);
        return response;
    }

    @Transactional(readOnly = true)
    public SearchResponse vector(Long projectId, SearchRequest request) {
        String query = request.getQuery() != null ? request.getQuery() : "";
        int limit = request.getLimit() != null ? request.getLimit() : 10;

        // MVP：用查询字符串的伪向量做近似检索。真实实现需要调用 embedding 模型。
        float[] vector = pseudoVector(query);
        List<SearchHit> hits = new ArrayList<>();
        try {
            embeddingRepository.searchByVector(projectId, vector, limit).forEach(e -> {
                SearchHit hit = new SearchHit();
                hit.setTargetType(e.getTargetType());
                hit.setTargetId(e.getTargetId());
                hit.setTitle(e.getTargetType() + "#" + e.getTargetId());
                hit.setText(e.getChunkText());
                hit.setScore(0.85);
                hits.add(hit);
            });
        } catch (Exception e) {
            // pgvector 可能未安装或没有 embedding 数据，返回空结果
        }

        SearchResponse response = new SearchResponse();
        response.setType("vector");
        response.setQuery(query);
        response.setResults(hits);
        return response;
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

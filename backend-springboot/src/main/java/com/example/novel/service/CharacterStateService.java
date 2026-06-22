package com.example.novel.service;

import com.example.novel.domain.CharacterState;
import com.example.novel.dto.CharacterStateDto;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.CharacterRepository;
import com.example.novel.repository.CharacterStateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CharacterStateService {

    private final CharacterStateRepository characterStateRepository;
    private final CharacterRepository characterRepository;

    @Transactional
    public CharacterStateDto.Response create(Long characterId, CharacterStateDto.CreateRequest req) {
        com.example.novel.domain.Character character = characterRepository.findById(characterId)
                .orElseThrow(() -> new NotFoundException("Character not found: " + characterId));
        CharacterState state = new CharacterState();
        state.setProjectId(character.getProjectId());
        state.setCharacterId(characterId);
        state.setChapterNo(req.getChapterNo());
        state.setCurrentLocation(req.getCurrentLocation());
        state.setPhysicalState(req.getPhysicalState());
        state.setMentalState(req.getMentalState());
        state.setKnownInformation(req.getKnownInformation());
        state.setUnknownInformation(req.getUnknownInformation());
        state.setRelationshipState(req.getRelationshipState());
        state.setCurrentGoal(req.getCurrentGoal());
        state.setStatusNote(req.getStatusNote());
        return toResponse(characterStateRepository.save(state));
    }

    @Transactional(readOnly = true)
    public List<CharacterStateDto.Response> listByCharacter(Long characterId) {
        return characterStateRepository.findByCharacterIdOrderByChapterNoDesc(characterId).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CharacterStateDto.Response> listByProject(Long projectId) {
        return characterStateRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    public CharacterState findById(Long id) {
        return characterStateRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("CharacterState not found: " + id));
    }

    private CharacterStateDto.Response toResponse(CharacterState state) {
        CharacterStateDto.Response dto = new CharacterStateDto.Response();
        dto.setId(state.getId());
        dto.setProjectId(state.getProjectId());
        dto.setCharacterId(state.getCharacterId());
        dto.setCharacterName(characterRepository.findById(state.getCharacterId()).map(com.example.novel.domain.Character::getName).orElse(null));
        dto.setChapterNo(state.getChapterNo());
        dto.setCurrentLocation(state.getCurrentLocation());
        dto.setPhysicalState(state.getPhysicalState());
        dto.setMentalState(state.getMentalState());
        dto.setKnownInformation(state.getKnownInformation());
        dto.setUnknownInformation(state.getUnknownInformation());
        dto.setRelationshipState(state.getRelationshipState());
        dto.setCurrentGoal(state.getCurrentGoal());
        dto.setStatusNote(state.getStatusNote());
        dto.setCreatedAt(state.getCreatedAt());
        return dto;
    }
}

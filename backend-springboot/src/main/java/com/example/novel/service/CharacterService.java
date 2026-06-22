package com.example.novel.service;

import com.example.novel.domain.Character;
import com.example.novel.domain.CharacterState;
import com.example.novel.dto.CharacterDto;
import com.example.novel.dto.CharacterStateDto;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.CharacterRepository;
import com.example.novel.repository.CharacterStateRepository;
import com.example.novel.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CharacterService {

    private final CharacterRepository characterRepository;
    private final CharacterStateRepository characterStateRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public CharacterDto.Response create(Long projectId, CharacterDto.CreateRequest request) {
        projectRepository.findById(projectId)
            .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
        Character character = new Character();
        character.setProjectId(projectId);
        character.setName(request.getName());
        character.setAlias(request.getAlias());
        character.setRoleType(request.getRoleType());
        character.setDescription(request.getDescription());
        character.setPersonality(request.getPersonality());
        character.setMotivation(request.getMotivation());
        character.setSecrets(request.getSecrets());
        character.setSpeechStyle(request.getSpeechStyle());
        character.setDialogueStyle(request.getDialogueStyle());
        character.setForbiddenChanges(request.getForbiddenChanges());
        return toResponse(characterRepository.save(character));
    }

    @Transactional(readOnly = true)
    public List<CharacterDto.Response> listByProject(Long projectId) {
        return characterRepository.findByProjectId(projectId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CharacterDto.Response get(Long id) {
        return toResponse(findById(id));
    }

    @Transactional
    public CharacterDto.Response update(Long id, CharacterDto.UpdateRequest request) {
        Character character = findById(id);
        if (request.getName() != null) character.setName(request.getName());
        if (request.getAlias() != null) character.setAlias(request.getAlias());
        if (request.getRoleType() != null) character.setRoleType(request.getRoleType());
        if (request.getDescription() != null) character.setDescription(request.getDescription());
        if (request.getPersonality() != null) character.setPersonality(request.getPersonality());
        if (request.getMotivation() != null) character.setMotivation(request.getMotivation());
        if (request.getSecrets() != null) character.setSecrets(request.getSecrets());
        if (request.getSpeechStyle() != null) character.setSpeechStyle(request.getSpeechStyle());
        if (request.getDialogueStyle() != null) character.setDialogueStyle(request.getDialogueStyle());
        if (request.getForbiddenChanges() != null) character.setForbiddenChanges(request.getForbiddenChanges());
        return toResponse(characterRepository.save(character));
    }

    @Transactional
    public void delete(Long id) {
        Character character = findById(id);
        characterStateRepository.deleteByCharacterId(character.getId());
        characterRepository.delete(character);
    }

    @Transactional
    public CharacterStateDto.Response createState(Long characterId, CharacterStateDto.CreateRequest request) {
        Character character = findById(characterId);
        CharacterState state = new CharacterState();
        state.setProjectId(character.getProjectId());
        state.setCharacterId(characterId);
        state.setChapterNo(request.getChapterNo());
        state.setCurrentLocation(request.getCurrentLocation());
        state.setPhysicalState(request.getPhysicalState());
        state.setMentalState(request.getMentalState());
        state.setKnownInformation(request.getKnownInformation());
        state.setUnknownInformation(request.getUnknownInformation());
        state.setRelationshipState(request.getRelationshipState());
        state.setCurrentGoal(request.getCurrentGoal());
        state.setStatusNote(request.getStatusNote());
        return toStateDto(characterStateRepository.save(state), character);
    }

    @Transactional(readOnly = true)
    public List<CharacterStateDto.Response> listStates(Long characterId) {
        Character character = findById(characterId);
        return characterStateRepository.findByProjectIdAndCharacterIdOrderByCreatedAtDesc(character.getProjectId(), characterId).stream()
            .map(s -> toStateDto(s, character)).collect(Collectors.toList());
    }

    public Character findById(Long id) {
        return characterRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Character not found: " + id));
    }

    public CharacterDto.Response toResponse(Character character) {
        CharacterDto.Response dto = new CharacterDto.Response();
        dto.setId(character.getId());
        dto.setProjectId(character.getProjectId());
        dto.setName(character.getName());
        dto.setAlias(character.getAlias());
        dto.setRoleType(character.getRoleType());
        dto.setDescription(character.getDescription());
        dto.setPersonality(character.getPersonality());
        dto.setMotivation(character.getMotivation());
        dto.setSecrets(character.getSecrets());
        dto.setSpeechStyle(character.getSpeechStyle());
        dto.setDialogueStyle(character.getDialogueStyle());
        dto.setForbiddenChanges(character.getForbiddenChanges());
        dto.setCreatedAt(character.getCreatedAt());
        dto.setUpdatedAt(character.getUpdatedAt());
        return dto;
    }

    private CharacterStateDto.Response toStateDto(CharacterState state, Character character) {
        CharacterStateDto.Response dto = new CharacterStateDto.Response();
        dto.setId(state.getId());
        dto.setProjectId(state.getProjectId());
        dto.setCharacterId(state.getCharacterId());
        dto.setCharacterName(character.getName());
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

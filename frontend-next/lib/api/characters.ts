import { apiFetch } from './client';
import type { Character, CharacterState } from '@/lib/types';

export function listCharacters(projectId: number): Promise<Character[]> {
  return apiFetch<Character[]>(`/api/projects/${projectId}/characters`);
}

export function getCharacter(id: number): Promise<Character> {
  return apiFetch<Character>(`/api/characters/${id}`);
}

export function createCharacter(projectId: number, data: Partial<Character>): Promise<Character> {
  return apiFetch<Character>(`/api/projects/${projectId}/characters`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updateCharacter(id: number, data: Partial<Character>): Promise<Character> {
  return apiFetch<Character>(`/api/characters/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function deleteCharacter(id: number): Promise<void> {
  return apiFetch<void>(`/api/characters/${id}`, {
    method: 'DELETE',
  });
}

export function listCharacterStates(characterId: number): Promise<CharacterState[]> {
  return apiFetch<CharacterState[]>(`/api/characters/${characterId}/states`);
}

export function createCharacterState(characterId: number, data: Partial<CharacterState>): Promise<CharacterState> {
  return apiFetch<CharacterState>(`/api/characters/${characterId}/states`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

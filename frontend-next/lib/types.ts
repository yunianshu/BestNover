export interface Project {
  id: number;
  name: string;
  genre?: string;
  style?: string;
  targetWords?: number;
  currentWords?: number;
  status?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface Task {
  id: number;
  projectId: number;
  taskType: string;
  title: string;
  description?: string;
  priority?: string;
  status?: string;
  relatedChapterNo?: number;
  relatedCharacterIds?: string;
  relatedForeshadowingIds?: string;
  dueChapterNo?: number;
  result?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface Chapter {
  id: number;
  projectId: number;
  volumeNo?: number;
  chapterNo: number;
  title?: string;
  content?: string;
  wordCount?: number;
  summary?: string;
  status?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface ChapterVersion {
  id: number;
  chapterId: number;
  versionNo: number;
  versionType?: string;
  content?: string;
  changeSummary?: string;
  qualityScore?: number;
  status?: string;
  createdAt?: string;
}

export interface ContextPackItem {
  id: number;
  contextPackId: number;
  itemType: string;
  sourceType?: string;
  sourceId?: number;
  title?: string;
  content?: string;
  priority?: number;
  tokenEstimate?: number;
}

export interface ContextPack {
  id: number;
  projectId: number;
  taskId?: number;
  chapterNo?: number;
  title?: string;
  content?: string;
  tokenEstimate?: number;
  status?: string;
  createdAt?: string;
  items?: ContextPackItem[];
}

export interface QualityIssue {
  id: number;
  reviewId: number;
  issueType?: string;
  severity?: string;
  location?: string;
  description?: string;
  suggestion?: string;
  status?: string;
}

export interface QualityReview {
  id: number;
  projectId: number;
  chapterId: number;
  versionId?: number;
  reviewType?: string;
  score?: number;
  summary?: string;
  createdAt?: string;
  issues?: QualityIssue[];
}

export interface AiFlavorIssue {
  id: number;
  reviewId: number;
  issueType?: string;
  severity?: string;
  location?: string;
  originalText?: string;
  problem?: string;
  suggestion?: string;
  revisedText?: string;
  status?: string;
}

export interface AiFlavorReview {
  id: number;
  projectId: number;
  chapterId: number;
  versionId?: number;
  aiFlavorScore?: number;
  clicheScore?: number;
  explanationScore?: number;
  rhythmScore?: number;
  dialogueScore?: number;
  emotionScore?: number;
  summary?: string;
  createdAt?: string;
  issues?: AiFlavorIssue[];
}

export interface ChapterCommit {
  id: number;
  projectId: number;
  chapterId?: number;
  versionId?: number;
  commitJson: ChapterCommitJson;
  status?: string;
  createdAt?: string;
  appliedAt?: string;
}

export interface ChapterCommitJson {
  chapterNo?: number;
  title?: string;
  summary?: string;
  events?: ChapterCommitEvent[];
  characterStateUpdates?: ChapterCommitCharacterUpdate[];
  foreshadowingUpdates?: ChapterCommitForeshadowingUpdate[];
  plotThreadUpdates?: ChapterCommitPlotThreadUpdate[];
  newTasks?: ChapterCommitNewTask[];
  continuityRisks?: ChapterCommitRisk[];
}

export interface ChapterCommitEvent {
  title?: string;
  location?: string;
  eventTime?: string;
  characters?: string[];
  description?: string;
  consequence?: string;
}

export interface ChapterCommitCharacterUpdate {
  characterName?: string;
  currentLocation?: string;
  physicalState?: string;
  mentalState?: string;
  knownInformation?: string;
  unknownInformation?: string;
  relationshipChanges?: string;
  currentGoal?: string;
}

export interface ChapterCommitForeshadowingUpdate {
  code?: string;
  status?: string;
  note?: string;
}

export interface ChapterCommitPlotThreadUpdate {
  code?: string;
  status?: string;
  progressNote?: string;
}

export interface ChapterCommitNewTask {
  taskType?: string;
  title?: string;
  description?: string;
  priority?: string;
  dueChapterNo?: number | null;
}

export interface ChapterCommitRisk {
  type?: string;
  severity?: string;
  description?: string;
  suggestion?: string;
}

export interface StreamEvent {
  type: 'step' | 'chunk' | 'done' | 'error';
  status?: string;
  message?: string;
  target?: string;
  content?: string;
  versionId?: number;
  chapterId?: number;
  jobId?: string;
}

export type Severity = 'critical' | 'high' | 'medium' | 'low';

export interface BibleEntry {
  id: number;
  projectId: number;
  sectionType: string;
  title: string;
  content: string;
  priority: number;
  isLocked: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface Character {
  id: number;
  projectId: number;
  name: string;
  alias?: string;
  roleType?: string;
  description?: string;
  personality?: string;
  motivation?: string;
  secrets?: string;
  speechStyle?: string;
  dialogueStyle?: string;
  forbiddenChanges?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface CharacterState {
  id: number;
  projectId: number;
  characterId: number;
  chapterNo?: number;
  currentLocation?: string;
  physicalState?: string;
  mentalState?: string;
  knownInformation?: string;
  unknownInformation?: string;
  relationshipState?: string;
  currentGoal?: string;
  statusNote?: string;
  createdAt?: string;
}

export interface Foreshadowing {
  id: number;
  projectId: number;
  code: string;
  title: string;
  type?: string;
  plantedChapterNo?: number;
  currentStatus?: string;
  expectedPayoffChapterNo?: number;
  actualPayoffChapterNo?: number;
  payoffMethod?: string;
  relatedCharacters?: string;
  relatedItems?: string;
  riskLevel?: string;
  notes?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface PlotThread {
  id: number;
  projectId: number;
  code?: string;
  title?: string;
  threadType?: string;
  description?: string;
  startChapterNo?: number;
  expectedEndChapterNo?: number;
  actualEndChapterNo?: number;
  currentStatus?: string;
  relatedCharacters?: string;
  relatedForeshadowings?: string;
  notes?: string;
  createdAt?: string;
  updatedAt?: string;
}

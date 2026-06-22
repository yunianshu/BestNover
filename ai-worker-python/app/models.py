from typing import Any, Dict, List, Optional

from pydantic import BaseModel, Field


class Job(BaseModel):
    jobId: str
    type: str
    payload: Dict[str, Any]


class JobStatus(BaseModel):
    jobId: str
    status: str = "pending"
    step: Optional[str] = None
    message: Optional[str] = None
    result: Optional[Dict[str, Any]] = None
    error: Optional[str] = None


class ContextPackItem(BaseModel):
    itemType: str
    sourceType: Optional[str] = None
    sourceId: Optional[int] = None
    title: str
    content: str
    priority: int = 0
    tokenEstimate: int = 0


class ChapterCommitEvent(BaseModel):
    title: str
    location: str = ""
    eventTime: str = ""
    characters: List[str] = Field(default_factory=list)
    description: str = ""
    consequence: str = ""


class CharacterStateUpdate(BaseModel):
    characterName: str
    currentLocation: str = ""
    physicalState: str = ""
    mentalState: str = ""
    knownInformation: str = ""
    unknownInformation: str = ""
    relationshipChanges: str = ""
    currentGoal: str = ""


class ForeshadowingUpdate(BaseModel):
    code: str
    status: str
    note: str = ""


class PlotThreadUpdate(BaseModel):
    code: str
    status: str
    progressNote: str = ""


class NewTask(BaseModel):
    taskType: str
    title: str
    description: str = ""
    priority: str = "medium"
    dueChapterNo: Optional[int] = None


class ContinuityRisk(BaseModel):
    type: str
    severity: str
    description: str
    suggestion: str = ""


class ChapterCommit(BaseModel):
    chapterNo: Optional[int] = None
    title: str = ""
    summary: str = ""
    events: List[ChapterCommitEvent] = Field(default_factory=list)
    characterStateUpdates: List[CharacterStateUpdate] = Field(default_factory=list)
    foreshadowingUpdates: List[ForeshadowingUpdate] = Field(default_factory=list)
    plotThreadUpdates: List[PlotThreadUpdate] = Field(default_factory=list)
    newTasks: List[NewTask] = Field(default_factory=list)
    continuityRisks: List[ContinuityRisk] = Field(default_factory=list)


class QualityIssue(BaseModel):
    issueType: str
    severity: str
    location: str = ""
    description: str = ""
    suggestion: str = ""


class QualityReview(BaseModel):
    score: int
    summary: str = ""
    issues: List[QualityIssue] = Field(default_factory=list)


class DeAiScores(BaseModel):
    clicheScore: int = 0
    explanationScore: int = 0
    rhythmScore: int = 0
    dialogueScore: int = 0
    emotionScore: int = 0


class DeAiIssue(BaseModel):
    issueType: str
    severity: str
    location: str = ""
    originalText: str = ""
    problem: str = ""
    suggestion: str = ""


class DeAiReview(BaseModel):
    aiFlavorScore: int
    summary: str = ""
    scores: DeAiScores = Field(default_factory=DeAiScores)
    issues: List[DeAiIssue] = Field(default_factory=list)

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS novel_project (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    genre VARCHAR(100),
    style TEXT,
    target_words BIGINT,
    current_words BIGINT DEFAULT 0,
    status VARCHAR(50) DEFAULT 'active',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_bible (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    section_type VARCHAR(100) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    priority INT DEFAULT 0,
    is_locked BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_chapter (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    volume_no INT,
    chapter_no INT NOT NULL,
    title VARCHAR(255),
    content TEXT,
    word_count INT DEFAULT 0,
    summary TEXT,
    status VARCHAR(50) DEFAULT 'draft',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(project_id, chapter_no)
);

CREATE TABLE IF NOT EXISTS novel_chapter_version (
    id BIGSERIAL PRIMARY KEY,
    chapter_id BIGINT NOT NULL REFERENCES novel_chapter(id),
    version_no INT NOT NULL,
    version_type VARCHAR(100),
    content TEXT NOT NULL,
    change_summary TEXT,
    quality_score INT,
    status VARCHAR(50) DEFAULT 'active',
    created_by VARCHAR(100),
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_character (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    name VARCHAR(255) NOT NULL,
    alias TEXT,
    role_type VARCHAR(100),
    description TEXT,
    personality TEXT,
    motivation TEXT,
    secrets TEXT,
    speech_style TEXT,
    dialogue_style TEXT,
    forbidden_changes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_character_state (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    character_id BIGINT NOT NULL REFERENCES novel_character(id),
    chapter_no INT,
    current_location VARCHAR(255),
    physical_state TEXT,
    mental_state TEXT,
    known_information TEXT,
    unknown_information TEXT,
    relationship_state TEXT,
    current_goal TEXT,
    status_note TEXT,
    current_realm VARCHAR(50),
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_foreshadowing (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    code VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    type VARCHAR(100),
    planted_chapter_no INT,
    current_status VARCHAR(50),
    expected_payoff_chapter_no INT,
    actual_payoff_chapter_no INT,
    payoff_method TEXT,
    related_characters TEXT,
    related_items TEXT,
    risk_level VARCHAR(50),
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(project_id, code)
);

CREATE TABLE IF NOT EXISTS novel_plot_thread (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    code VARCHAR(50),
    title VARCHAR(255),
    thread_type VARCHAR(100),
    description TEXT,
    start_chapter_no INT,
    expected_end_chapter_no INT,
    actual_end_chapter_no INT,
    current_status VARCHAR(50),
    related_characters TEXT,
    related_foreshadowings TEXT,
    notes TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_task (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    task_type VARCHAR(100),
    title VARCHAR(255),
    description TEXT,
    priority VARCHAR(50) DEFAULT 'medium',
    status VARCHAR(50) DEFAULT 'pending',
    related_chapter_no INT,
    related_character_ids TEXT,
    related_foreshadowing_ids TEXT,
    due_chapter_no INT,
    result TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_context_pack (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    task_id BIGINT REFERENCES novel_task(id),
    chapter_no INT,
    title VARCHAR(255),
    content TEXT,
    token_estimate INT,
    status VARCHAR(50) DEFAULT 'created',
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_context_pack_item (
    id BIGSERIAL PRIMARY KEY,
    context_pack_id BIGINT NOT NULL REFERENCES novel_context_pack(id),
    item_type VARCHAR(100),
    source_type VARCHAR(100),
    source_id BIGINT,
    title VARCHAR(255),
    content TEXT,
    priority INT DEFAULT 0,
    token_estimate INT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_chapter_commit (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_id BIGINT REFERENCES novel_chapter(id),
    version_id BIGINT REFERENCES novel_chapter_version(id),
    commit_json JSONB NOT NULL,
    status VARCHAR(50) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT NOW(),
    applied_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS novel_quality_review (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_id BIGINT NOT NULL REFERENCES novel_chapter(id),
    version_id BIGINT REFERENCES novel_chapter_version(id),
    review_type VARCHAR(100),
    score INT,
    summary TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_quality_issue (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES novel_quality_review(id),
    issue_type VARCHAR(100),
    severity VARCHAR(50),
    location TEXT,
    description TEXT,
    suggestion TEXT,
    status VARCHAR(50) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_author_style_profile (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    style_name VARCHAR(255),
    description TEXT,
    sentence_rhythm TEXT,
    dialogue_style TEXT,
    narration_style TEXT,
    emotion_style TEXT,
    action_style TEXT,
    preferred_patterns TEXT,
    forbidden_patterns TEXT,
    good_samples TEXT,
    bad_samples TEXT,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_forbidden_phrase (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    phrase TEXT NOT NULL,
    phrase_type VARCHAR(100),
    severity VARCHAR(50),
    max_count_per_chapter INT DEFAULT 0,
    replacement_strategy TEXT,
    enabled BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_ai_flavor_review (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_id BIGINT NOT NULL REFERENCES novel_chapter(id),
    version_id BIGINT REFERENCES novel_chapter_version(id),
    ai_flavor_score INT,
    cliche_score INT,
    explanation_score INT,
    rhythm_score INT,
    dialogue_score INT,
    emotion_score INT,
    summary TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_ai_flavor_issue (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES novel_ai_flavor_review(id),
    issue_type VARCHAR(100),
    severity VARCHAR(50),
    location TEXT,
    original_text TEXT,
    problem TEXT,
    suggestion TEXT,
    revised_text TEXT,
    status VARCHAR(50) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS novel_embedding (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    target_type VARCHAR(50),
    target_id BIGINT,
    chunk_text TEXT,
    embedding VECTOR(1536),
    metadata JSONB,
    created_at TIMESTAMP DEFAULT NOW()
);

-- Phase 0: 运行基础设施表
-- 流水线运行实例(一次批量/单章/整本生成的顶层记录)
CREATE TABLE IF NOT EXISTS novel_pipeline_run (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    run_type VARCHAR(50) NOT NULL,
    start_chapter_no INT,
    end_chapter_no INT,
    status VARCHAR(50) DEFAULT 'pending',
    config_json JSONB,
    current_chapter_no INT,
    current_stage VARCHAR(100),
    progress FLOAT DEFAULT 0,
    error_message TEXT,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_pipeline_run_project ON novel_pipeline_run(project_id, status);

-- 阶段执行记录(每章每个阶段的执行明细,支持断点续传与排查)
CREATE TABLE IF NOT EXISTS novel_pipeline_stage_run (
    id BIGSERIAL PRIMARY KEY,
    pipeline_run_id BIGINT NOT NULL REFERENCES novel_pipeline_run(id),
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_no INT,
    stage VARCHAR(100) NOT NULL,
    status VARCHAR(50) DEFAULT 'pending',
    input_json JSONB,
    output_json JSONB,
    error_message TEXT,
    retry_count INT DEFAULT 0,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_stage_run_lookup ON novel_pipeline_stage_run(pipeline_run_id, chapter_no, stage);

-- LLM 调用记录(每次 Worker 调用的输入输出/token/耗时/成本,排查金钥匙)
CREATE TABLE IF NOT EXISTS novel_ai_job (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    pipeline_run_id BIGINT REFERENCES novel_pipeline_run(id),
    stage_run_id BIGINT REFERENCES novel_pipeline_stage_run(id),
    job_type VARCHAR(100) NOT NULL,
    model_name VARCHAR(100),
    prompt_code VARCHAR(100),
    prompt_version VARCHAR(50),
    input_json JSONB,
    output_text TEXT,
    parsed_json JSONB,
    status VARCHAR(50) DEFAULT 'pending',
    error_message TEXT,
    retry_count INT DEFAULT 0,
    token_input INT,
    token_output INT,
    cost_estimate NUMERIC(12, 6),
    latency_ms BIGINT,
    started_at TIMESTAMP,
    finished_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_ai_job_lookup ON novel_ai_job(project_id, job_type, status, created_at);

-- Phase 1A: 大纲基础闭环表
-- 大纲表(逐章大纲,对应 Node 的 chapters/outline/chapter_XXXX.json)
CREATE TABLE IF NOT EXISTS novel_outline (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_no INT NOT NULL,
    version_no INT DEFAULT 1,
    title VARCHAR(255),
    summary TEXT NOT NULL,
    key_events JSONB NOT NULL,
    characters_involved JSONB,
    location VARCHAR(255),
    mood VARCHAR(100),
    chapter_hook TEXT,
    foreshadowing_field TEXT,
    power_progression TEXT,
    story_beat VARCHAR(50),
    emotional_arc TEXT,
    tension_points JSONB,
    chapter_goal TEXT,
    payoff_design TEXT,
    main_antagonist TEXT,
    status VARCHAR(50) DEFAULT 'draft',
    overall_score FLOAT,
    review_json JSONB,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW(),
    UNIQUE(project_id, chapter_no, version_no)
);
CREATE INDEX IF NOT EXISTS idx_outline_lookup ON novel_outline(project_id, chapter_no, status);

-- 大纲审查报告(对应 Node 的 chapters/outline_review/*.json)
CREATE TABLE IF NOT EXISTS novel_outline_review (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    outline_id BIGINT REFERENCES novel_outline(id),
    chapter_no INT NOT NULL,
    round_no INT DEFAULT 1,
    candidate_no INT DEFAULT 1,
    overall_score FLOAT,
    verdict VARCHAR(50),
    strengths JSONB,
    weaknesses JSONB,
    suggestions JSONB,
    continuity_issues JSONB,
    edits JSONB,
    local_analysis JSONB,
    status VARCHAR(50) DEFAULT 'completed',
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_outline_review_lookup ON novel_outline_review(project_id, chapter_no);

-- 候选赛马记录(对应 Node 的 logs/outline_candidates/ 和 logs/draft_candidates/)
CREATE TABLE IF NOT EXISTS novel_generation_candidate (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES novel_project(id),
    chapter_no INT NOT NULL,
    stage VARCHAR(20) NOT NULL,
    round_no INT DEFAULT 1,
    attempt_no INT DEFAULT 1,
    candidate_no INT DEFAULT 1,
    content TEXT,
    review_score FLOAT,
    review_json JSONB,
    is_promoted BOOLEAN DEFAULT FALSE,
    failure_reason TEXT,
    created_at TIMESTAMP DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_candidate_lookup ON novel_generation_candidate(project_id, chapter_no, stage, round_no);

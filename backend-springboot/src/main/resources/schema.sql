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

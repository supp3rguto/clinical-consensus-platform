CREATE TABLE videos (
    id BIGSERIAL PRIMARY KEY,
    external_video_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    channel_name VARCHAR(255),
    search_query VARCHAR(255),
    view_count_at_capture BIGINT,
    selection_criteria TEXT,
    captured_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE models (
    id BIGSERIAL PRIMARY KEY,
    model_key VARCHAR(100) NOT NULL UNIQUE,
    display_name VARCHAR(150) NOT NULL,
    family VARCHAR(32) NOT NULL CHECK (family IN ('LLM_CLOUD', 'LLM_LOCAL', 'CLASSICAL_ML', 'LEXICON')),
    provider VARCHAR(64) NOT NULL,
    version VARCHAR(64) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE comments (
    id BIGSERIAL PRIMARY KEY,
    external_comment_id VARCHAR(128) NOT NULL UNIQUE,
    video_id BIGINT NOT NULL REFERENCES videos(id),
    text_content TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_INFERENCE'
        CHECK (status IN ('PENDING_INFERENCE', 'EVALUATED', 'ARBITRATED')),
    ground_truth_label VARCHAR(32)
        CHECK (ground_truth_label IN ('INDICATOR', 'IDEATION', 'BEHAVIOR', 'ATTEMPT')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE inference_jobs (
    id UUID PRIMARY KEY,
    status VARCHAR(32) NOT NULL
        CHECK (status IN ('QUEUED', 'RUNNING', 'COMPLETED', 'PARTIAL_FAILURE', 'FAILED')),
    target_model_keys JSONB NOT NULL,
    pipeline_version VARCHAR(64) NOT NULL,
    total_expected_predictions INTEGER NOT NULL DEFAULT 0,
    completed_predictions INTEGER NOT NULL DEFAULT 0,
    failed_predictions INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ
);

CREATE TABLE model_predictions (
    id BIGSERIAL PRIMARY KEY,
    comment_id BIGINT NOT NULL REFERENCES comments(id) ON DELETE CASCADE,
    model_id BIGINT NOT NULL REFERENCES models(id),
    job_id UUID REFERENCES inference_jobs(id),
    pipeline_version VARCHAR(64) NOT NULL,
    execution_status VARCHAR(24) NOT NULL
        CHECK (execution_status IN ('SUCCESS', 'TIMEOUT', 'ERROR')),
    predicted_label VARCHAR(32)
        CHECK (predicted_label IN ('INDICATOR', 'IDEATION', 'BEHAVIOR', 'ATTEMPT')),
    confidence_score DOUBLE PRECISION,
    reasoning TEXT,
    feature_attributions JSONB NOT NULL DEFAULT '{}'::jsonb,
    latency_ms INTEGER NOT NULL DEFAULT 0,
    error_code VARCHAR(64),
    error_message TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_prediction_comment_model_version
        UNIQUE (comment_id, model_id, pipeline_version)
);

CREATE TABLE clinical_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    comment_id BIGINT NOT NULL REFERENCES comments(id) ON DELETE CASCADE,
    reviewer_id VARCHAR(128) NOT NULL,
    previous_status VARCHAR(32) NOT NULL,
    previous_label VARCHAR(32),
    assigned_label VARCHAR(32) NOT NULL
        CHECK (assigned_label IN ('INDICATOR', 'IDEATION', 'BEHAVIOR', 'ATTEMPT')),
    notes TEXT,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_comments_video_status ON comments(video_id, status);
CREATE INDEX idx_predictions_comment ON model_predictions(comment_id);
CREATE INDEX idx_predictions_model_status ON model_predictions(model_id, execution_status);
CREATE INDEX idx_audit_comment_time ON clinical_audit_logs(comment_id, occurred_at DESC);
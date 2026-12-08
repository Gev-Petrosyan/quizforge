-- QuizForge schema. Flyway is the single source of truth; Hibernate only validates.
-- Enum-like columns are VARCHAR + CHECK so values stay readable and migrations stay simple.

CREATE TABLE profiles
(
    id                       BIGSERIAL PRIMARY KEY,
    display_name             VARCHAR(80)  NOT NULL,
    preferred_question_count SMALLINT     NOT NULL DEFAULT 5
        CONSTRAINT ck_profiles_question_count CHECK (preferred_question_count BETWEEN 3 AND 8),
    timer_enabled            BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE topics
(
    id          BIGSERIAL PRIMARY KEY,
    slug        VARCHAR(60)  NOT NULL CONSTRAINT uq_topics_slug UNIQUE,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500) NOT NULL,
    category    VARCHAR(60)  NOT NULL,
    -- Curated baseline popularity (0-100); combined with real attempt counts at query time.
    popularity  SMALLINT     NOT NULL CONSTRAINT ck_topics_popularity CHECK (popularity BETWEEN 0 AND 100),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- A generated quiz is immutable: regeneration creates a new quiz, so attempts always
-- reference exactly the questions, options and explanations the learner saw.
CREATE TABLE quizzes
(
    id             BIGSERIAL PRIMARY KEY,
    profile_id     BIGINT      NOT NULL CONSTRAINT fk_quizzes_profile REFERENCES profiles (id),
    topic_id       BIGINT      NOT NULL CONSTRAINT fk_quizzes_topic REFERENCES topics (id),
    difficulty     VARCHAR(10) NOT NULL CONSTRAINT ck_quizzes_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    question_count SMALLINT    NOT NULL CONSTRAINT ck_quizzes_question_count CHECK (question_count BETWEEN 1 AND 20),
    provider       VARCHAR(20) NOT NULL CONSTRAINT ck_quizzes_provider CHECK (provider IN ('DEMO', 'ANTHROPIC')),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_quizzes_profile_created ON quizzes (profile_id, created_at DESC);
CREATE INDEX ix_quizzes_topic ON quizzes (topic_id);

CREATE TABLE quiz_questions
(
    id            BIGSERIAL PRIMARY KEY,
    quiz_id       BIGINT        NOT NULL CONSTRAINT fk_questions_quiz REFERENCES quizzes (id) ON DELETE CASCADE,
    position      SMALLINT      NOT NULL CONSTRAINT ck_questions_position CHECK (position >= 0),
    text          VARCHAR(600)  NOT NULL,
    explanation   VARCHAR(1200) NOT NULL,
    source_title  VARCHAR(200),
    source_url    VARCHAR(500),
    CONSTRAINT uq_questions_quiz_position UNIQUE (quiz_id, position)
);

CREATE TABLE quiz_options
(
    id          BIGSERIAL PRIMARY KEY,
    question_id BIGINT       NOT NULL CONSTRAINT fk_options_question REFERENCES quiz_questions (id) ON DELETE CASCADE,
    position    SMALLINT     NOT NULL CONSTRAINT ck_options_position CHECK (position BETWEEN 0 AND 3),
    text        VARCHAR(250) NOT NULL,
    is_correct  BOOLEAN      NOT NULL,
    CONSTRAINT uq_options_question_position UNIQUE (question_id, position)
);
-- Exactly-one-correct is enforced in the service; the database guarantees "at most one".
CREATE UNIQUE INDEX uq_options_one_correct_per_question ON quiz_options (question_id) WHERE is_correct;

CREATE TABLE quiz_attempts
(
    id               BIGSERIAL PRIMARY KEY,
    profile_id       BIGINT       NOT NULL CONSTRAINT fk_attempts_profile REFERENCES profiles (id),
    quiz_id          BIGINT       NOT NULL CONSTRAINT fk_attempts_quiz REFERENCES quizzes (id),
    status           VARCHAR(15)  NOT NULL CONSTRAINT ck_attempts_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED')),
    started_at       TIMESTAMPTZ  NOT NULL,
    submitted_at     TIMESTAMPTZ,
    total_questions  SMALLINT     NOT NULL,
    correct_count    SMALLINT,
    longest_streak   SMALLINT,
    accuracy         NUMERIC(7, 6),
    attempt_score    NUMERIC(7, 6),
    duration_seconds INTEGER,
    version          BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_attempts_completion CHECK (
        (status = 'IN_PROGRESS' AND submitted_at IS NULL AND correct_count IS NULL)
            OR (status = 'COMPLETED' AND submitted_at IS NOT NULL AND correct_count IS NOT NULL
            AND longest_streak IS NOT NULL AND accuracy IS NOT NULL AND attempt_score IS NOT NULL
            AND duration_seconds IS NOT NULL)),
    CONSTRAINT ck_attempts_counts CHECK (correct_count IS NULL OR correct_count BETWEEN 0 AND total_questions)
);
CREATE INDEX ix_attempts_profile_status_submitted ON quiz_attempts (profile_id, status, submitted_at DESC);
CREATE INDEX ix_attempts_quiz ON quiz_attempts (quiz_id);

CREATE TABLE attempt_answers
(
    id                 BIGSERIAL PRIMARY KEY,
    attempt_id         BIGINT  NOT NULL CONSTRAINT fk_answers_attempt REFERENCES quiz_attempts (id) ON DELETE CASCADE,
    question_id        BIGINT  NOT NULL CONSTRAINT fk_answers_question REFERENCES quiz_questions (id),
    -- NULL means the question was left unanswered (scored as incorrect).
    selected_option_id BIGINT CONSTRAINT fk_answers_option REFERENCES quiz_options (id),
    is_correct         BOOLEAN NOT NULL,
    CONSTRAINT uq_answers_attempt_question UNIQUE (attempt_id, question_id)
);

-- One row per adaptation parameter set; shared by settings and by every event snapshot.
CREATE TABLE adaptation_settings
(
    id                      BIGSERIAL PRIMARY KEY,
    profile_id              BIGINT        NOT NULL CONSTRAINT uq_settings_profile UNIQUE
        CONSTRAINT fk_settings_profile REFERENCES profiles (id),
    previous_mastery_weight NUMERIC(5, 4) NOT NULL,
    latest_attempt_weight   NUMERIC(5, 4) NOT NULL,
    accuracy_weight         NUMERIC(5, 4) NOT NULL,
    streak_weight           NUMERIC(5, 4) NOT NULL,
    easy_upper_threshold    NUMERIC(5, 4) NOT NULL,
    hard_lower_threshold    NUMERIC(5, 4) NOT NULL,
    hysteresis_margin       NUMERIC(5, 4) NOT NULL,
    initial_mastery         NUMERIC(5, 4) NOT NULL,
    -- Incremented by every reset; events carry the epoch they were recorded in.
    epoch                   INTEGER       NOT NULL DEFAULT 1,
    last_reset_at           TIMESTAMPTZ,
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_settings_mastery_weights CHECK (previous_mastery_weight + latest_attempt_weight = 1),
    CONSTRAINT ck_settings_score_weights CHECK (accuracy_weight + streak_weight = 1),
    CONSTRAINT ck_settings_thresholds CHECK (easy_upper_threshold < hard_lower_threshold),
    CONSTRAINT ck_settings_ranges CHECK (
        latest_attempt_weight BETWEEN 0 AND 1 AND accuracy_weight BETWEEN 0 AND 1
            AND hysteresis_margin BETWEEN 0 AND 1 AND initial_mastery BETWEEN 0 AND 1)
);

CREATE TABLE topic_mastery
(
    id                 BIGSERIAL PRIMARY KEY,
    profile_id         BIGINT        NOT NULL CONSTRAINT fk_mastery_profile REFERENCES profiles (id),
    topic_id           BIGINT        NOT NULL CONSTRAINT fk_mastery_topic REFERENCES topics (id),
    mastery            NUMERIC(7, 6) NOT NULL CONSTRAINT ck_mastery_range CHECK (mastery BETWEEN 0 AND 1),
    current_difficulty VARCHAR(10)   NOT NULL CONSTRAINT ck_mastery_difficulty CHECK (current_difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    attempts_count     INTEGER       NOT NULL DEFAULT 0,
    last_attempt_at    TIMESTAMPTZ,
    updated_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    version            BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_mastery_profile_topic UNIQUE (profile_id, topic_id)
);

CREATE TABLE adaptation_events
(
    id                      BIGSERIAL PRIMARY KEY,
    profile_id              BIGINT        NOT NULL CONSTRAINT fk_events_profile REFERENCES profiles (id),
    epoch                   INTEGER       NOT NULL,
    event_type              VARCHAR(20)   NOT NULL CONSTRAINT ck_events_type CHECK (event_type IN ('ATTEMPT_COMPLETED', 'SETTINGS_UPDATED', 'RESET')),
    topic_id                BIGINT CONSTRAINT fk_events_topic REFERENCES topics (id),
    attempt_id              BIGINT CONSTRAINT fk_events_attempt REFERENCES quiz_attempts (id),
    previous_mastery        NUMERIC(7, 6),
    new_mastery             NUMERIC(7, 6),
    accuracy                NUMERIC(7, 6),
    streak_score            NUMERIC(7, 6),
    attempt_score           NUMERIC(7, 6),
    previous_difficulty     VARCHAR(10),
    new_difficulty          VARCHAR(10),
    decision                VARCHAR(20)   CONSTRAINT ck_events_decision CHECK (decision IN ('INCREASED', 'DECREASED', 'UNCHANGED', 'HELD_BY_MARGIN', 'STEP_LIMITED')),
    reason                  VARCHAR(1000) NOT NULL,
    -- Snapshot of the parameters in force when the event was recorded.
    previous_mastery_weight NUMERIC(5, 4) NOT NULL,
    latest_attempt_weight   NUMERIC(5, 4) NOT NULL,
    accuracy_weight         NUMERIC(5, 4) NOT NULL,
    streak_weight           NUMERIC(5, 4) NOT NULL,
    easy_upper_threshold    NUMERIC(5, 4) NOT NULL,
    hard_lower_threshold    NUMERIC(5, 4) NOT NULL,
    hysteresis_margin       NUMERIC(5, 4) NOT NULL,
    initial_mastery         NUMERIC(5, 4) NOT NULL,
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_events_attempt UNIQUE (attempt_id),
    CONSTRAINT ck_events_attempt_payload CHECK (
        event_type <> 'ATTEMPT_COMPLETED' OR (topic_id IS NOT NULL AND attempt_id IS NOT NULL
            AND previous_mastery IS NOT NULL AND new_mastery IS NOT NULL AND accuracy IS NOT NULL
            AND streak_score IS NOT NULL AND attempt_score IS NOT NULL
            AND previous_difficulty IS NOT NULL AND new_difficulty IS NOT NULL AND decision IS NOT NULL))
);
CREATE INDEX ix_events_profile_created ON adaptation_events (profile_id, id DESC);
CREATE INDEX ix_events_profile_topic ON adaptation_events (profile_id, topic_id, id);

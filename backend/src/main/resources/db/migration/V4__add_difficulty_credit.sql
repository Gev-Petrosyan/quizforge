-- 1. Difficulty credit: the attempt score that enters the mastery update is now
--    performance_score × difficulty_credit(quiz_difficulty). Events store all three so each decision stays
--    explainable. Events recorded before this migration keep NULL here: their attempt_score had no credit.
ALTER TABLE adaptation_events
    ADD COLUMN performance_score NUMERIC(7, 6),
    ADD COLUMN quiz_difficulty   VARCHAR(10),
    ADD COLUMN difficulty_credit NUMERIC(3, 2);

ALTER TABLE adaptation_events
    ADD CONSTRAINT ck_events_quiz_difficulty CHECK (quiz_difficulty IS NULL OR quiz_difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    ADD CONSTRAINT ck_events_difficulty_credit CHECK (difficulty_credit IS NULL OR difficulty_credit > 0 AND difficulty_credit <= 1),
    ADD CONSTRAINT ck_events_performance_score CHECK (performance_score IS NULL OR performance_score BETWEEN 0 AND 1),
    ADD CONSTRAINT ck_events_credit_payload CHECK (
        (performance_score IS NULL AND quiz_difficulty IS NULL AND difficulty_credit IS NULL)
            OR (performance_score IS NOT NULL AND quiz_difficulty IS NOT NULL AND difficulty_credit IS NOT NULL));

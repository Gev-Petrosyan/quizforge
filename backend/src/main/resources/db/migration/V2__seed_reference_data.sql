-- Prototype profile. Authentication is out of scope; the API resolves this profile by default
-- (see ProfileContext), while ownership checks are still enforced per profile in every service.
INSERT INTO profiles (id, display_name, preferred_question_count, timer_enabled)
VALUES (1, 'Demo learner', 5, TRUE);
SELECT setval(pg_get_serial_sequence('profiles', 'id'), (SELECT max(id) FROM profiles));

-- Initial adaptation parameters from the specification.
INSERT INTO adaptation_settings (profile_id, previous_mastery_weight, latest_attempt_weight, accuracy_weight,
                                 streak_weight, easy_upper_threshold, hard_lower_threshold, hysteresis_margin,
                                 initial_mastery)
VALUES (1, 0.7500, 0.2500, 0.8000, 0.2000, 0.4000, 0.7500, 0.0300, 0.5000);

INSERT INTO topics (slug, name, description, category, popularity)
VALUES ('java-core', 'Java Core',
        'Language fundamentals, collections, generics, exceptions and the JVM memory model.',
        'Programming', 92),
       ('algorithms', 'Algorithms & Data Structures',
        'Complexity analysis, sorting, searching, trees, graphs and dynamic programming.',
        'Computer Science', 90),
       ('sql-databases', 'SQL & Relational Databases',
        'Queries, joins, indexes, transactions, isolation levels and schema design.',
        'Data', 88),
       ('spring-boot', 'Spring Boot',
        'Dependency injection, auto-configuration, web MVC, data access and transactions.',
        'Frameworks', 85),
       ('computer-networks', 'Computer Networks',
        'The TCP/IP stack, HTTP, DNS, TLS and how data moves across the internet.',
        'Infrastructure', 74),
       ('astronomy', 'Astronomy & Space',
        'The solar system, stars, galaxies and the physics that governs them.',
        'Science', 70);

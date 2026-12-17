-- Minimal independent report data. Every report has a qualifying row.
CREATE TABLE institution (institution_id text, onboarding_screening_flow_id uuid, metadata jsonb);
INSERT INTO institution VALUES ('COBALT_COURSES', gen_random_uuid(), '{"behaviorBridgeAccountTypesEnabled":true}'),
                               ('COBALT', gen_random_uuid(), NULL);
CREATE TABLE account (
    account_id uuid DEFAULT gen_random_uuid(), institution_id text, role_id text, test_account boolean,
    metadata jsonb, email_address text, first_name text, last_name text,
    created timestamptz DEFAULT '2026-01-01', account_source_id text DEFAULT 'EMAIL_PASSWORD'
);
INSERT INTO account (institution_id, role_id, test_account, metadata, email_address)
SELECT institution_id, role_id, is_test, jsonb_build_object('behaviorBridge', jsonb_build_object('accountType', label)),
       label || '@example.org'
FROM institution CROSS JOIN (VALUES
    ('PATIENT', false, 'PARENT'), ('PATIENT', false, 'MENTAL_HEALTH_PROFESSIONAL'),
    ('ADMINISTRATOR', false, 'ADMINISTRATOR'), ('PATIENT', true, 'TEST_ONLY'), ('PATIENT', false, 'USER')
) t(role_id, is_test, label);
CREATE VIEW v_account AS SELECT * FROM account;

CREATE TABLE analytics_native_event (
    analytics_native_event_id uuid DEFAULT gen_random_uuid(), institution_id text, account_id uuid,
    analytics_native_event_type_id text DEFAULT 'PAGE_VIEW_SIGN_IN', timestamp timestamptz DEFAULT '2026-01-02',
    session_id uuid DEFAULT gen_random_uuid(), client_device_id uuid DEFAULT gen_random_uuid(), ip_address inet,
    data jsonb, referring_campaign text, referring_message_id uuid, app_name text, app_version text,
    client_device_time_zone text, webapp_url text, user_agent text, user_agent_device_family text DEFAULT 'desktop'
);
INSERT INTO analytics_native_event (institution_id, account_id, ip_address)
SELECT institution_id, account_id, '192.0.2.1' FROM account;
INSERT INTO analytics_native_event (institution_id) VALUES ('COBALT_COURSES');
CREATE TABLE account_client_device (client_device_id uuid);
CREATE TABLE account_invite (
    institution_id text, email_address text, claimed boolean DEFAULT false,
    created timestamptz DEFAULT '2026-01-01', last_updated timestamptz
);
INSERT INTO account_invite (institution_id, email_address) SELECT institution_id, email_address FROM account;
INSERT INTO account_invite (institution_id, email_address) VALUES ('COBALT_COURSES','unclaimed@example.org');
CREATE TABLE message_log (
    institution_id text, message_type_id text, message_id uuid, created timestamptz, message_status_id text,
    delivered timestamptz, delivery_failed timestamptz, delivery_failed_reason text, serialized_message jsonb
);
CREATE TABLE mv_analytics_dwell_time (
    institution_id text, account_id uuid, course_unit_id uuid, session_id uuid, dwell_time_seconds double precision,
    page_view_type text, page_viewed_at timestamptz, dwell_num int, page_view_data jsonb
);
CREATE TABLE mv_analytics_course_unit_video_rollup (
    institution_id text, account_id uuid, course_unit_id uuid, session_id uuid, course_session_id uuid,
    first_event_at timestamptz, last_event_at timestamptz, cumulative_watched_seconds double precision,
    initialization_error_count int, max_percent_complete double precision, play_start_event_count int,
    playback_stream_id text, seek_event_count int
);
CREATE TABLE v_group_session (group_session_id uuid, title text, institution_id text);
CREATE TABLE group_session_reservation (
    account_id uuid, group_session_reservation_id uuid, group_session_id uuid, canceled boolean, created timestamptz
);

CREATE TABLE course (course_id uuid DEFAULT gen_random_uuid(), title text, reporting_key text);
INSERT INTO course (title, reporting_key) VALUES ('Sleep', 'bb_sleep'), ('MCB','bb_mcb');
CREATE TABLE institution_course AS SELECT institution_id, course_id FROM institution CROSS JOIN course;
CREATE TABLE course_module (course_module_id uuid, course_id uuid);
CREATE TABLE course_unit (course_unit_id uuid, course_module_id uuid, course_unit_type_id text,
                          reporting_key text, title text, screening_flow_id uuid);
CREATE TABLE course_session AS
SELECT gen_random_uuid() AS course_session_id, account_id, course_id, 'IN_PROGRESS' AS course_session_status_id,
       created, NULL::timestamptz AS completed_at FROM account CROSS JOIN course WHERE reporting_key = 'bb_sleep';
CREATE TABLE course_session_unit (course_session_id uuid, course_unit_id uuid, completed_at timestamptz,
                                  course_session_unit_status_id text, completion_message text);
CREATE TABLE course_session_optional_module (course_session_id uuid, course_module_id uuid);

CREATE TABLE screening AS
SELECT gen_random_uuid() AS screening_id, gen_random_uuid() AS active_screening_version_id, name, key
FROM (VALUES ('Onboarding','bb_onboarding_1'), ('Parenting Teens Wrap Up','bb_teens_postcourse_needs'),
             ('Understanding Trauma Wrap Up','bb_trauma_postcourse_needs'),
             ('Building Healthy Sleep Wrap Up','bb_sleep_postcourse_needs')) t(name, key);
CREATE TABLE screening_version AS SELECT screening_id, active_screening_version_id AS screening_version_id FROM screening;
CREATE TABLE screening_flow AS
SELECT i.institution_id, s.name, s.screening_id, gen_random_uuid() AS active_screening_flow_version_id,
       CASE WHEN s.name='Onboarding' THEN i.onboarding_screening_flow_id ELSE gen_random_uuid() END AS screening_flow_id
FROM institution i CROSS JOIN screening s;
CREATE TABLE screening_flow_version AS
SELECT screening_flow_id, active_screening_flow_version_id AS screening_flow_version_id, screening_id AS initial_screening_id
FROM screening_flow;
CREATE TABLE screening_question AS
SELECT gen_random_uuid() AS screening_question_id, active_screening_version_id AS screening_version_id,
       'Feedback' AS question_text, 'FREEFORM_TEXT' AS screening_answer_format_id,
       jsonb_build_object('reporting', jsonb_build_object('key',key,'courseFeedback',name='Parenting Teens Wrap Up')) AS metadata
FROM screening;
CREATE TABLE screening_session AS
SELECT gen_random_uuid() AS screening_session_id, f.active_screening_flow_version_id AS screening_flow_version_id,
       f.screening_id, a.account_id AS target_account_id, a.account_id AS created_by_account_id,
       a.created, true AS completed, a.created AS completed_at, false AS crisis_indicated, false AS skipped,
       NULL::timestamptz AS skipped_at, NULL::uuid AS group_session_id, cs.course_session_id
FROM account a JOIN course_session cs USING (account_id) JOIN screening_flow f USING (institution_id)
WHERE f.name <> 'Onboarding' OR a.email_address <> 'USER@example.org';
CREATE TABLE v_screening_session_screening AS
SELECT gen_random_uuid() AS screening_session_screening_id, screening_session_id, screening_version_id
FROM screening_session JOIN screening_version USING (screening_id);
CREATE TABLE v_screening_session_answered_screening_question AS
SELECT gen_random_uuid() AS screening_session_answered_screening_question_id, screening_session_screening_id, screening_question_id
FROM v_screening_session_screening JOIN screening_question USING (screening_version_id);
CREATE TABLE screening_answer_option (
    screening_answer_option_id uuid, answer_option_text text, display_order int, score int, freeform_supplement boolean
);
CREATE TABLE v_screening_answer AS
SELECT gen_random_uuid() AS screening_answer_id, screening_session_answered_screening_question_id,
       NULL::uuid AS screening_answer_option_id, 'Mother' AS text, 1 AS answer_order, '2026-01-02'::timestamptz AS created
FROM v_screening_session_answered_screening_question;
CREATE FUNCTION set_last_updated() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RETURN NEW; END $$;

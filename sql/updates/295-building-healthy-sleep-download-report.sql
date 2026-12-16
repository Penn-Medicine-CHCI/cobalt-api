BEGIN;
SELECT _v.register_patch('297-building-healthy-sleep-download-report', NULL, NULL);

-- Deploy the API that recognizes this report type before applying this patch.
INSERT INTO report_type (report_type_id, description, display_order)
VALUES ('COURSE_BUILDING_HEALTHY_SLEEP_DOWNLOAD', 'Analytics - Building Healthy Sleep Download', 126);

COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';
ALTER TABLE kb_items ADD COLUMN IF NOT EXISTS submitted_at timestamptz,
 ADD COLUMN IF NOT EXISTS previous_id varchar(7) REFERENCES kb_items(content_id) ON DELETE RESTRICT;
CREATE UNIQUE INDEX IF NOT EXISTS one_kb_revision ON kb_items(previous_id) WHERE previous_id IS NOT NULL;
ALTER TABLE organisations ADD COLUMN IF NOT EXISTS phone_validated boolean NOT NULL DEFAULT false;
CREATE UNIQUE INDEX IF NOT EXISTS one_pending_deletion ON data_requests(user_pid)
 WHERE record_type='Deletion request' AND closed_at IS NULL AND user_pid IS NOT NULL;
CREATE INDEX IF NOT EXISTS chat_owner ON chat_sessions(user_pid,started_at DESC);
CREATE OR REPLACE VIEW v_kb_public AS
 SELECT content_id,title,topic,content_text,language,source_type,source_reference,evidence_level,
 review_date,content_version,is_fictional,expiry_date
 FROM kb_items WHERE approval_status='Clinically approved' AND expiry_date>=CURRENT_DATE AND superseded_by IS NULL;
DO $grant$
BEGIN
 IF EXISTS (SELECT FROM pg_roles WHERE rolname='chifaa_app') THEN
  GRANT SELECT ON v_kb_public TO chifaa_app;
  GRANT SELECT,INSERT,UPDATE ON kb_items,organisations,chat_sessions,messages,safety_events,data_requests TO chifaa_app;
  GRANT SELECT,INSERT,DELETE ON organisation_languages TO chifaa_app;
  GRANT DELETE ON users TO chifaa_app;
  GRANT INSERT ON access_log TO chifaa_app;
  GRANT USAGE ON SEQUENCE kb_seq,org_seq,request_seq TO chifaa_app;
 END IF;
END $grant$;
COMMIT;
-- For an EXISTING database created with the original schema only.
-- Backup first. Do not automatically delete or rewrite records on a conflict.
BEGIN;
CREATE UNIQUE INDEX IF NOT EXISTS uq_consents_current ON consents(user_pid, consent_purpose)
  WHERE user_pid IS NOT NULL AND consent_status = 'Given';
ALTER TABLE kb_items DROP CONSTRAINT IF EXISTS chk_review_if_approved;
ALTER TABLE kb_items ADD CONSTRAINT chk_review_if_approved
  CHECK (approval_status <> 'Clinically approved' OR
      (review_date IS NOT NULL AND expiry_date IS NOT NULL AND clinical_reviewer IS NOT NULL));
CREATE OR REPLACE VIEW v_kb_public AS
SELECT content_id, title, topic, content_text, language, source_type,
       source_reference, evidence_level, review_date, content_version, is_fictional, expiry_date
FROM kb_items
WHERE approval_status = 'Clinically approved'
  AND expiry_date >= CURRENT_DATE
  AND NOT EXISTS (SELECT 1 FROM kb_items replacement
    WHERE replacement.content_id = kb_items.superseded_by
      AND replacement.approval_status = 'Clinically approved');
COMMIT;

BEGIN;
ALTER TABLE consents DROP CONSTRAINT consents_consent_status_check,
 ADD CONSTRAINT consents_consent_status_check CHECK (consent_status IN ('Given','Withdrawn','Expired','Declined')),
 ADD COLUMN decided_at timestamptz;
UPDATE consents SET decided_at=given_at;
ALTER TABLE consents ALTER COLUMN decided_at SET DEFAULT now(), ALTER COLUMN decided_at SET NOT NULL,
 ALTER COLUMN given_at DROP NOT NULL,
 ADD CONSTRAINT decision_time CHECK ((consent_status='Declined') = (given_at IS NULL));
COMMIT;

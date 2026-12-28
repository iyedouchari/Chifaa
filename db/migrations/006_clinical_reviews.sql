BEGIN;
SET LOCAL lock_timeout = '5s';
CREATE TABLE IF NOT EXISTS clinical_reviews (
  content_id varchar(7) REFERENCES kb_items(content_id) ON DELETE CASCADE,
  staff_id varchar(10) REFERENCES staff(staff_id) ON DELETE RESTRICT,
  decision varchar(12) NOT NULL CHECK (decision IN ('Suitable','Revise')),
  reviewed_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (content_id,staff_id)
);
GRANT SELECT, INSERT, UPDATE ON clinical_reviews TO chifaa_app;
COMMIT;

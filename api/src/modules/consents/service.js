'use strict';
const { CONSENT_VERSION, PURPOSES } = require('./texts');
const { invalid, ApiError } = require('../../utils/errors');
async function grant(client, userId, purpose) {
  // The caller locks the user row, or has just created the account.
  await client.query(
    "UPDATE consents SET consent_status = 'Expired' WHERE user_pid = $1 AND consent_purpose = $2 AND consent_status = 'Given' AND consent_version <> $3",
    [userId, purpose, CONSENT_VERSION]);
  await client.query(
    "INSERT INTO consents (user_pid, consent_purpose, consent_version, consent_status, given_at, capture_method) SELECT $1::uuid, $2::varchar, $3::varchar, 'Given', now(), 'In-app' WHERE NOT EXISTS (SELECT 1 FROM consents WHERE user_pid = $1 AND consent_purpose = $2 AND consent_status = 'Given')",
    [userId, purpose, CONSENT_VERSION]);
}
async function list(pool, userId) {
  const { rows } = await pool.query(
    'SELECT consent_id, consent_purpose, consent_version, consent_status, decided_at, given_at, withdrawn_at, capture_method FROM consents WHERE user_pid = $1 ORDER BY decided_at DESC, consent_id DESC',
    [userId]);
  return rows;
}
async function hasConsent(pool, userId, purpose) {
  const { rows } = await pool.query(
    "SELECT 1 FROM consents WHERE user_pid = $1 AND consent_purpose = $2 AND consent_status = 'Given' AND consent_version = $3",
    [userId, purpose, CONSENT_VERSION]);
  return rows.length > 0;
}
async function change(pool, userId, purpose, body) {
  if (!PURPOSES.includes(purpose) || !body || typeof body.given !== 'boolean' || body.version !== CONSENT_VERSION) {
    throw invalid('Provide a supported purpose, consent choice and current text version');
  }
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    const user = await client.query('SELECT user_pid FROM users WHERE user_pid = $1 FOR UPDATE', [userId]);
    if (!user.rowCount) throw new ApiError(401, 'ACCOUNT_UNAVAILABLE', 'Account unavailable');
    if (body.given) {
      if (purpose !== 'Service use' && !await hasConsent(client, userId, 'Service use')) {
        throw new ApiError(403, 'SERVICE_CONSENT_REQUIRED', 'Service consent is required');
      }
      await grant(client, userId, purpose);
    } else {
      await client.query("UPDATE consents SET consent_status = 'Withdrawn', withdrawn_at = now() WHERE user_pid = $1 AND consent_purpose = $2 AND consent_status = 'Given'", [userId, purpose]);
    }
    await client.query('COMMIT');
  } catch (error) {
    await client.query('ROLLBACK'); throw error;
  } finally { client.release(); }
  return list(pool, userId);
}
module.exports = { grant, list, hasConsent, change };

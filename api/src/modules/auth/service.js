'use strict';
const { normalizePhone, hashPhone, encryptIdentity } = require('../../utils/identity');
const { validateProfile, PROFILE_COLUMNS } = require('../users/profile');
const { CONSENT_VERSION, PURPOSES } = require('../consents/texts');
const { grant } = require('../consents/service');
const { ApiError, invalid } = require('../../utils/errors');

function validateRegistration(body) {
  if (!body || body.age_confirmed_18plus !== true) throw invalid('Registration requires confirmation of age 18+');
  if (typeof body.registration_ticket !== 'string' || body.consent_version !== CONSENT_VERSION ||
      !body.consents || body.consents.service !== true || typeof body.consents.health !== 'boolean' ||
      typeof body.consents.survey !== 'boolean') throw invalid('Complete all three consent choices using the current text version');
  return validateProfile(body.profile);
}
function authService({ pool, config, otp, issueAccessToken }) {
  function request(body) {
    if (!config.demoOtp) throw new ApiError(503, 'OTP_UNAVAILABLE', 'SMS is not configured');
    if (body?.age_confirmed_18plus !== true) throw invalid('Confirmation of age 18+ is required');
    const id = otp.request(normalizePhone(body.phone));
    return { challenge_id: id, expires_in: 300 };
  }
  async function verify(body) {
    const phone = otp.verify(body?.challenge_id, body?.code);
    const { rows } = await pool.query('SELECT user_pid FROM identities WHERE phone_hash = $1', [hashPhone(phone, config.phoneHashKey)]);
    if (rows.length) return { status: 'authenticated', access_token: issueAccessToken(rows[0].user_pid) };
    return { status: 'registration_required', registration_ticket: otp.issueTicket(phone) };
  }
  async function register(body) {
    const profile = validateRegistration(body);
    const claim = otp.claimTicket(body.registration_ticket);
    let success = false, client;
    try {
      client = await pool.connect();
      await client.query('BEGIN');
      const { rows } = await client.query(
        `INSERT INTO users (age_band, governorate, preferred_language, access_channel, age_confirmed_18plus, last_active_date)
        VALUES ($1,$2,$3,'App',TRUE,CURRENT_DATE) RETURNING ${PROFILE_COLUMNS}`,
        [profile.age_band, profile.governorate, profile.preferred_language]);
      const user = rows[0];
      await client.query('INSERT INTO identities (user_pid, phone_number_enc, phone_hash, display_name_enc) VALUES ($1,$2,$3,$4)',
        [user.user_pid, encryptIdentity(claim.phone, config.encryptionKey), hashPhone(claim.phone, config.phoneHashKey),
          profile.display_name ? encryptIdentity(profile.display_name, config.encryptionKey) : null]);
      if (profile.display_name) user.display_name = profile.display_name;
      await grant(client, user.user_pid, PURPOSES[0]);
      for (const [key,purpose] of [['health',PURPOSES[1]],['survey',PURPOSES[2]]]) {
        if (body.consents[key]) await grant(client,user.user_pid,purpose);
        else await client.query(`INSERT INTO consents(user_pid,consent_purpose,consent_version,consent_status,capture_method)
          VALUES($1,$2,$3,'Declined','In-app')`,[user.user_pid,purpose,CONSENT_VERSION]);
      }
      await client.query('COMMIT');
      success = true;
      return { status: 'authenticated', access_token: issueAccessToken(user.user_pid), user };
    } catch (error) {
      if (client) await client.query('ROLLBACK');
      if (error.code === '23505') throw new ApiError(409, 'ACCOUNT_ALREADY_EXISTS', 'Verify the phone again to sign in');
      throw error;
    } finally { if (client) client.release(); claim.finish(success); }
  }
  return { request, verify, register };
}
module.exports = { authService, validateRegistration };

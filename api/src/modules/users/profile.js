'use strict';
const { decryptIdentity } = require('../../utils/identity');
const { invalid, ApiError } = require('../../utils/errors');
const AGE_BANDS = ['18–29','30–39','40–49','50–59','60+'];
const GOVERNORATES = ['TN-11','TN-12','TN-13','TN-14','TN-21','TN-22','TN-23','TN-31','TN-32','TN-33','TN-34','TN-41','TN-42','TN-43','TN-51','TN-52','TN-53','TN-61','TN-71','TN-72','TN-73','TN-81','TN-82','TN-83'];
const LANGUAGES = ['Darija','French','MSA','Mixed'];
function validateProfile(body) {
  if (!body || typeof body !== 'object' || !AGE_BANDS.includes(body.age_band) ||
      !GOVERNORATES.includes(body.governorate) || !LANGUAGES.includes(body.preferred_language)) {
    throw invalid('Provide a valid age_band, governorate and preferred_language');
  }
  const name = body.display_name;
  if (name != null && (typeof name !== 'string' || name.trim().length > 64 || /[\x00-\x1f\x7f]/.test(name))) {
    throw invalid('Invalid display_name');
  }
  const display_name = name === undefined ? undefined : name?.trim() || null;
  const profile = { age_band: body.age_band, governorate: body.governorate, preferred_language: body.preferred_language };
  if (name !== undefined) profile.display_name = display_name;
  return profile;
}
const PROFILE_COLUMNS = 'user_pid, age_band, governorate, preferred_language, registration_date, last_active_date, age_confirmed_18plus';
async function readProfile(db, id, key, includePhone = false) {
  const { rows: [user] } = await db.query(`SELECT ${PROFILE_COLUMNS}, display_name_enc, phone_number_enc
    FROM users LEFT JOIN identities USING(user_pid) WHERE user_pid=$1`, [id]);
  if (!user) throw new ApiError(401, 'ACCOUNT_UNAVAILABLE', 'Account unavailable');
  const { display_name_enc, phone_number_enc, ...fields } = user;
  if (includePhone && phone_number_enc) {
    fields.phone = decryptIdentity(phone_number_enc,key).replace(/^\+216(\d{8})$/, '$1');
  }
  if (display_name_enc) fields.display_name = decryptIdentity(display_name_enc, key);
  return fields;
}
module.exports = { readProfile, validateProfile, PROFILE_COLUMNS, AGE_BANDS, GOVERNORATES, LANGUAGES };

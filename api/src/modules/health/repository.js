const {CONSENT_VERSION} = require('../consents/texts');
async function read(db,id){
  const profile = await db.query(`SELECT cancer_type,care_phase,diagnosis_period_band,diagnosis_year,
    facility_type,fertility_info_interest, ARRAY(SELECT treatment_type FROM health_profile_treatments
    WHERE user_pid=$1 ORDER BY treatment_type) treatments FROM health_profiles WHERE user_pid=$1`,[id]);
  const history = await db.query(`SELECT to_char(checkin_date,'YYYY-MM-DD') date,
    ARRAY(SELECT side_effect FROM checkin_side_effects e WHERE e.checkin_id=c.checkin_id ORDER BY side_effect) effects
    FROM health_checkins c WHERE user_pid=$1 ORDER BY checkin_date,checkin_id`,[id]);
  return {profile:profile.rows[0]||{},history:history.rows,catalogue:require('./catalogue.json')};
}
async function save(db,id,p){
  await db.query(`INSERT INTO health_profiles(user_pid,cancer_type,care_phase,diagnosis_period_band,
    diagnosis_year,facility_type,fertility_info_interest,health_consent_version)
    VALUES($1,$2,$3,$4,$5,$6,$7,$8) ON CONFLICT(user_pid) DO UPDATE SET
    cancer_type=$2,care_phase=$3,diagnosis_period_band=$4,diagnosis_year=$5,facility_type=$6,
    fertility_info_interest=$7,health_consent_version=$8,updated_at=now()`,
    [id,p.cancer_type,p.care_phase,p.diagnosis_period_band,p.diagnosis_year,p.facility_type,p.fertility_info_interest,CONSENT_VERSION]);
  await db.query('DELETE FROM health_profile_treatments WHERE user_pid=$1',[id]);
  await db.query('INSERT INTO health_profile_treatments SELECT $1::uuid,unnest($2::text[])',[id,p.treatments]);
}
async function add(db,id,p){
  const result=await db.query('INSERT INTO health_checkins(user_pid,checkin_date) VALUES($1,$2) RETURNING checkin_id',[id,p.date]);
  await db.query('INSERT INTO checkin_side_effects SELECT $1::uuid,unnest($2::text[])',[result.rows[0].checkin_id,p.effects]);
}
module.exports={read,save,add};

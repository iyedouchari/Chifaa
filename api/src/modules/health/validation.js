const {z} = require('zod');
const {invalid} = require('../../utils/errors');
const catalogue = require('./catalogue.json');
const unique = values => z.array(z.enum(values)).max(values.length)
  .refine(a => new Set(a).size === a.length && (!a.includes('Prefer not to say') || a.length === 1));
const profile = z.strictObject({
  cancer_type:z.enum(['Breast','Cervical','Other','Prefer not to say']).nullish(),
  care_phase:z.enum(catalogue.phases.map(p=>p.code)).nullish(),
  diagnosis_period_band:z.enum(['<1 yr','1–2 yrs','3–5 yrs','>5 yrs']).nullish(),
  diagnosis_year:z.int().min(1950).max(new Date().getFullYear()).nullish(),
  facility_type:z.enum(['Public hospital','Private clinic','Abroad','Prefer not to say']).nullish(),
  fertility_info_interest:z.boolean().nullish(),
  treatments:unique(['Surgery','Reconstruction','Chemotherapy','Radiotherapy','Hormone therapy','Targeted therapy','Immunotherapy','Prefer not to say'])
});
const checkin = z.strictObject({
  date:z.iso.date().refine(d=>d>='0001-01-01' && d<=new Date().toISOString().slice(0,10)),
  effects:unique(catalogue.effects.map(e=>e.code))
});
function validate(schema,body){
  const result=schema.safeParse(body);
  if(!result.success) throw invalid('Invalid health fields');
  return result.data;
}
module.exports={profile,checkin,validate};

'use strict';
// Temporary student-demo wording. Replace with CHIFAA-approved versions before real use.
const CONSENT_VERSION = 'v0.2';
const PURPOSES = ['Service use', 'Health data', 'Survey'];
const TEXTS = [
  { purpose: PURPOSES[0], required: true,
    fr: 'Je consens à utiliser le service CHIFAA. Aucun diagnostic ni dosage médical ne sera fourni. Ne saisissez aucune donnée réelle.',
    ar: 'أوافق على استخدام خدمة شفاء. لا تقدم تشخيصاً أو جرعات طبية. لا تدخل أي بيانات حقيقية.' },
  { purpose: PURPOSES[1], required: false,
    fr: 'Je consens à enregistrer mon parcours, mes bilans et mes conversations fictives. En cas de détresse détectée, un signalement est transmis à l’équipe de sécurité. Ce service ne garantit pas une intervention immédiate. Je peux retirer mon consentement.',
    ar: 'أوافق على تسجيل معلومات صحية ومحادثات خيالية وإرسال تنبيه لفريق السلامة عند رصد ضيق دون ضمان تدخل فوري. يمكنني سحب موافقتي.' },
  { purpose: PURPOSES[2], required: false,
    fr: 'Je consens à répondre à une enquête fictive et facultative. Je peux retirer mon consentement.',
    ar: 'أوافق على المشاركة في استبيان تجريبي اختياري. يمكنني سحب موافقتي.' }
];
module.exports = { CONSENT_VERSION, PURPOSES, TEXTS };

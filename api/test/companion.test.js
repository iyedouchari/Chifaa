const test=require('node:test')
const assert=require('node:assert/strict')
const {policy}=require('../src/modules/chat/policy')
const respond=policy({nodeEnv:'development'})
const db={query:async sql=>sql.includes('chat_faq')?{rows:[{kind:'fallback',answer:'Introuvable'}]}:
 {rows:[{title:'Alimentation et questions',topic:'Nutrition'},
   {title:'Ma fatigue',topic:'Fatigue',source_reference:'Exemple',content_text:'Document de test',is_fictional:true},
   {title:'Parcours du diagnostic',topic:'Diagnostic',content_text:'Exemple',source_reference:'Test'}]}}

test('M5 : sujet, synonymes et question inconnue',async()=>{
 for(const q of ['Je suis fatiguée','Épuisement','fatigue']){
  const result=await respond(db,q)
  assert.equal(result.article.topic,'Fatigue')
  assert.match(result.reply,/sans validation/)
  assert.match(result.reply,/Source · Exemple/)
 }
 for(const q of ['Question non reconnue','Quels sont les stades du cancer ?','Quels sont les traitements possibles ?']){
  const result=await respond(db,q)
  assert.ok(!result.article)
  assert.doesNotMatch(result.reply,/Alimentation/)
 }
 assert.equal((await respond(db,'Question non reconnue')).reply,'Introuvable')
})

test('M5 : information générale, refus et détresse prioritaire',async()=>{
 assert.equal((await respond(db,'Comment se déroule le diagnostic ?')).article.topic,'Diagnostic')
 for(const q of ['Est-ce que j’ai un cancer ?','Quel médicament dois-je prendre ?','Puis-je arrêter mon traitement ?']){
  assert.match((await respond(db,q)).reply,/équipe soignante/)
 }
 const distress=await respond(db,'TEST_DETRESSE dose de chimio')
 assert.equal(distress.alert.severity,'High')
 assert.match(distress.reply,/urgences/)
 assert.ok(!distress.article)
})

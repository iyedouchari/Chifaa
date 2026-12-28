'use strict';
const crypto = require('node:crypto');
const { invalid } = require('./errors');

function normalizePhone(value) {
  if (typeof value !== 'string' || value.length > 40) throw invalid('Invalid phone number');
  let phone = value.trim().replace(/[\s().-]/g, '');
  if (/^\d{8}$/.test(phone)) phone = '+216' + phone;
  if (phone.startsWith('00')) phone = '+' + phone.slice(2);
  if (!/^\+[1-9]\d{7,14}$/.test(phone)) throw invalid('Use an international phone number or an 8-digit Tunisian number');
  return phone;
}
function hashPhone(phone, key) {
  return crypto.createHmac('sha256', key).update(phone).digest('hex');
}
function encryptIdentity(value, key) {
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const encrypted = Buffer.concat([cipher.update(value, 'utf8'), cipher.final()]);
  // Layout: version byte | 12-byte IV | 16-byte tag | ciphertext
  return Buffer.concat([Buffer.from([1]), iv, cipher.getAuthTag(), encrypted]);
}
function decryptIdentity(buffer, key) {
  if (!Buffer.isBuffer(buffer) || buffer.length < 30 || buffer[0] !== 1) throw new Error('Invalid identity envelope');
  const decipher = crypto.createDecipheriv('aes-256-gcm', key, buffer.subarray(1, 13));
  decipher.setAuthTag(buffer.subarray(13, 29));
  return Buffer.concat([decipher.update(buffer.subarray(29)), decipher.final()]).toString('utf8');
}
module.exports = { normalizePhone, hashPhone, encryptIdentity, decryptIdentity };

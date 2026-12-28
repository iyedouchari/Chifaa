'use strict';
function loadConfig(env = process.env) {
  const nodeEnv = env.NODE_ENV || 'development';
  const key = name => {
    if (!/^[a-f0-9]{64}$/i.test(env[name] || '')) throw new Error(name + ' must be 64 hexadecimal characters');
    return Buffer.from(env[name], 'hex');
  };
  if (!env.DATABASE_URL) throw new Error('DATABASE_URL is required');
  const port = Number(env.PORT || 8080);
  if (!Number.isInteger(port) || port < 1 || port > 65535) throw new Error('Invalid PORT');
  if (nodeEnv === 'production' && env.DEMO_OTP === 'true') throw new Error('Simulated OTP is disabled in production');
  const jwtSecret = key('JWT_SECRET');
  const encryptionKey = key('ENCRYPTION_KEY');
  const phoneHashKey = key('PHONE_HASH_KEY');
  if (jwtSecret.equals(encryptionKey) || jwtSecret.equals(phoneHashKey) || encryptionKey.equals(phoneHashKey)) {
    throw new Error('Use independently generated keys');
  }
  return { nodeEnv, port, distressRules:env.CHIFAA_DISTRESS_RULES, supportText:env.CHIFAA_SUPPORT_TEXT, databaseUrl: env.DATABASE_URL, jwtSecret, encryptionKey, phoneHashKey,
    emulatorSms: env.CHIFAA_EMULATOR_SMS === 'true',
    demoOtp: nodeEnv === 'development' && env.DEMO_OTP === 'true' };
}
module.exports = { loadConfig };

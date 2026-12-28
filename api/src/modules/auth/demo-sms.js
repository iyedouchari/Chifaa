'use strict';
const {execFile} = require('node:child_process');
const {promisify} = require('node:util');
const path = require('node:path');
const execute = promisify(execFile);

async function adb(...args) {
  const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT ||
    path.join(process.env.LOCALAPPDATA || '', 'Android', 'Sdk');
  const binary = path.join(sdk, 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb');
  const {stdout} = await execute(binary, args, {windowsHide:true, timeout:5000});
  return stdout;
}

// Deliver only to the designated local AVD, never to a physical phone.
async function simulateSms(code, run = adb) {
  if (!/^\d{6}$/.test(code)) throw new Error('Code invalide');
  const devices = await run('devices');
  for (const line of devices.split('\n')) {
    const serial = /^(emulator-\d+)\s+device\s*$/.exec(line)?.[1];
    if (!serial) continue;
    const name = (await run('-s',serial,'shell','getprop','ro.boot.qemu.avd_name')).trim();
    if (!['CHIFAA','CHIFAA_API_35'].includes(name)) continue;
    const result = await run('-s',serial,'emu','sms','send','5556',
      'CHIFAA - Code de verification : ' + code + '. Valable 5 minutes. SMS simule.');
    if (!result.trim().endsWith('OK')) throw new Error('SMS refuse');
    return true;
  }
  return false;
}

function deliverDemo(config, code) {
  if (config.nodeEnv !== 'development' || !config.demoOtp) return;

  if (!config.emulatorSms) return;
  simulateSms(code).catch(() => false).then(sent => {
    console.info(sent ? 'SMS envoyé à l’émulateur CHIFAA.' : 'SMS indisponible. Vérifiez le simulateur.');
  });
}
module.exports = {simulateSms, deliverDemo};

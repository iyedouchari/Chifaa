'use strict';
const crypto = require('node:crypto');
const { ApiError, invalid } = require('../../utils/errors');

class OtpStore {
  constructor({ key, deliver, now = Date.now, codeFactory = () => String(crypto.randomInt(0, 1_000_000)).padStart(6, '0') }) {
    this.key = key; this.deliver = deliver; this.now = now; this.codeFactory = codeFactory;
    this.challenges = new Map(); this.lastRequest = new Map(); this.tickets = new Map();
  }
  digest(id, code) { return crypto.createHmac('sha256', this.key).update(id + ':' + code).digest(); }
  prune() {
    const now = this.now();
    for (const [key, value] of this.challenges) if (value.exp <= now) this.challenges.delete(key);
    for (const [key, value] of this.tickets) if (value.exp <= now) this.tickets.delete(key);
    for (const [key, value] of this.lastRequest) if (now - value >= 60_000) this.lastRequest.delete(key);
  }
  request(phone) {
    this.prune();
    const now = this.now();
    if (this.lastRequest.has(phone)) throw new ApiError(429, 'OTP_COOLDOWN', 'Wait 60 seconds before requesting another code');
    if (this.challenges.size >= 1000 || this.lastRequest.size >= 1000) throw new ApiError(503, 'OTP_BUSY', 'Try again later');
    for (const [id, value] of this.challenges) if (value.phone === phone) this.challenges.delete(id);
    const id = crypto.randomUUID(), code = this.codeFactory();
    this.challenges.set(id, { phone, digest: this.digest(id, code), exp: now + 300_000, attempts: 0 });
    this.lastRequest.set(phone, now);
    this.deliver(id, code); // Demo delivery only; never return OTP in API response
    return id;
  }
  verify(id, code) {
    this.prune();
    if (typeof id !== 'string' || typeof code !== 'string' || !/^\d{6}$/.test(code)) throw invalid('Invalid verification code');
    const item = this.challenges.get(id);
    if (!item) throw new ApiError(400, 'OTP_INVALID', 'Invalid or expired verification');
    item.attempts++;
    if (!crypto.timingSafeEqual(item.digest, this.digest(id, code))) {
      if (item.attempts >= 5) this.challenges.delete(id);
      throw new ApiError(400, 'OTP_INVALID', 'Invalid or expired verification');
    }
    this.challenges.delete(id);
    return item.phone;
  }
  issueTicket(phone) {
    this.prune();
    if (this.tickets.size >= 1000) throw new ApiError(503, 'OTP_BUSY', 'Try again later');
    const ticket = crypto.randomUUID();
    this.tickets.set(ticket, { phone, exp: this.now() + 900_000, busy: false });
    return ticket;
  }
  claimTicket(ticket) {
    this.prune();
    const item = this.tickets.get(ticket);
    if (!item || item.busy) throw new ApiError(400, 'TICKET_INVALID', 'Verify your phone again');
    item.busy = true;
    return { phone: item.phone,
      finish: success => { if (success) this.tickets.delete(ticket); else item.busy = false; } };
  }
}
module.exports = { OtpStore };

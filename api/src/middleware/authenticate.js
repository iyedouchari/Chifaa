'use strict';
const jwt = require('jsonwebtoken');
const { ApiError } = require('../utils/errors');

function createAuth(config) {
  const revoked = new Map();
  function logout(req,res) {
    revoked.set(req.session.jti,req.session.exp);
    res.json({status:'signed_out'});
  }
  const issueAccessToken = userId => jwt.sign({ role: 'patient' }, config.jwtSecret, {
    jwtid: require('node:crypto').randomUUID(), algorithm: 'HS256', subject: userId, issuer: 'chifaa-api', audience: 'chifaa-mobile', expiresIn: '30m'
  });
  function authenticate(req, res, next) {
    const match = /^Bearer (\S+)$/.exec(req.get('Authorization') || '');
    if (!match) return next(new ApiError(401, 'AUTH_REQUIRED', 'Verify your phone to sign in'));
    try {
      const claims = jwt.verify(match[1], config.jwtSecret, { algorithms: ['HS256'], issuer: 'chifaa-api', audience: 'chifaa-mobile' });
      if (claims.role !== 'patient' || typeof claims.sub !== 'string' || !/^[a-f0-9-]{36}$/i.test(claims.sub)) throw new Error('Invalid token claims');
      for(const [id,exp] of revoked) if(exp<=Date.now()/1000) revoked.delete(id);
      if(!claims.jti || revoked.has(claims.jti)) throw Error('Invalid session');
      req.session = claims;
      req.userId = claims.sub;
      next();
    } catch { next(new ApiError(401, 'AUTH_REQUIRED', 'Session expired or invalid')); }
  }
  return { issueAccessToken, authenticate, logout };
}
module.exports = { createAuth };

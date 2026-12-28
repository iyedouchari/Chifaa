'use strict';
const express = require('express');
const { authService } = require('./modules/auth/service');
const { OtpStore } = require('./modules/auth/otp');
const { deliverDemo } = require('./modules/auth/demo-sms');
const { createAuth } = require('./middleware/authenticate');
const { ApiError } = require('./utils/errors');
const { validateProfile, readProfile } = require('./modules/users/profile');
const consents = require('./modules/consents/service');
const { CONSENT_VERSION, TEXTS } = require('./modules/consents/texts');

function createApp({ pool, config, otpStore }) {
  const app = express();
  app.disable('x-powered-by');
  app.use((req,res,next)=>{
    res.set('X-Content-Type-Options','nosniff')
    res.set('Referrer-Policy','no-referrer')
    res.set('X-Frame-Options','DENY')
    next()
  })
  app.use(express.json({ limit: '32kb' }));
  app.use((req, res, next) => { res.set('Cache-Control', 'no-store'); next(); });

  const { issueAccessToken, authenticate: verify, logout } = createAuth(config);
  const authenticate = [verify, async (req,res,next)=>{
    const account=await pool.query('SELECT 1 FROM users WHERE user_pid=$1',[req.userId])
    if(!account.rowCount)throw new ApiError(401,'ACCOUNT_UNAVAILABLE','Compte indisponible')
    next()
  }];
  const otp = otpStore || new OtpStore({ key: config.phoneHashKey,
    deliver: (_id, code) => deliverDemo(config, code) });
  const auth = authService({ pool, config, otp, issueAccessToken });
  const requireServiceConsent = async (req, res, next) => {
    if (!await consents.hasConsent(pool, req.userId, 'Service use')) {
      throw new ApiError(403, 'SERVICE_CONSENT_REQUIRED', 'Service consent is required');
    }
    next();
  };

  app.get(['/health', '/sante'], (req, res) => res.json({ status: 'ok' }));
  app.get(['/health/db', '/sante/db'], async (req, res) => {
    try {
      const { rows } = await pool.query("SELECT count(*)::int AS tables FROM pg_catalog.pg_tables WHERE schemaname = current_schema()");
      const tables = rows[0].tables;
      res.status(tables === 23 ? 200 : 503).json({ status: tables === 23 ? 'ok' : 'schema_incomplete', tables });
    } catch {
      res.status(503).json({ status: 'database_unavailable' });
    }
  });
  const router = express.Router();
  router.get('/consents/texts', (req, res) => res.json({ version: CONSENT_VERSION, fictional: true, texts: TEXTS }));
  router.post('/auth/otp/request', (req, res) => res.json(auth.request(req.body)));
  router.post('/auth/otp/verify', async (req, res) => res.json(await auth.verify(req.body)));
  router.post('/auth/logout',authenticate,logout);
  router.post('/auth/register', async (req, res) => res.status(201).json(await auth.register(req.body)));
  router.get('/consents', authenticate, async (req, res) => res.json({ consents: await consents.list(pool, req.userId) }));
  const changeConsent = async (req, res) => res.json({ consents: await consents.change(pool, req.userId, req.params.purpose, req.body) });
  router.patch('/consents/:purpose', authenticate, changeConsent);
  router.put('/consents/:purpose', authenticate, changeConsent);
  const { encryptIdentity } = require('./utils/identity');
  const { transaction, patient } = require('./utils/operations');
  const profile = async (req, res) => {
    const data = req.method === 'GET' ? null : validateProfile(req.body);
    const result = await transaction(pool, async db => {
      await patient(db, req.userId);
      if (data) {
        await db.query(`UPDATE users SET age_band=$2, governorate=$3, preferred_language=$4,
          last_active_date=CURRENT_DATE WHERE user_pid=$1`,
          [req.userId, data.age_band, data.governorate, data.preferred_language]);
        if (data.display_name !== undefined) {
          const encrypted = data.display_name ? encryptIdentity(data.display_name, config.encryptionKey) : null;
          await db.query('UPDATE identities SET display_name_enc=$2 WHERE user_pid=$1', [req.userId, encrypted]);
        }
      }
      return readProfile(db, req.userId, config.encryptionKey, true);
    });
    res.json(result);
  };
  for (const method of ['get','put','patch']) {
    router[method]('/users/me', authenticate, requireServiceConsent, profile);
  }
  require('./modules/health/routes')(router,pool,authenticate);
  const staff=require('./modules/staff/routes')(app,router,pool,config);
  require('./modules/knowledge/routes')(router,pool,authenticate,requireServiceConsent,staff);
  require('./modules/directory/routes')(router,pool,authenticate,requireServiceConsent,staff);
  require('./modules/chat/routes')(router,pool,authenticate,config);
  require('./modules/safety/routes')(router,pool,staff);
  require('./modules/privacy/routes')(router,pool,authenticate,staff,config);
  app.use('/api/v1', router);
  app.use((req, res) => res.status(404).json({ error: { code: 'NOT_FOUND', message: 'Endpoint not found' } }));
  app.use((error, req, res, next) => {
    if (error instanceof ApiError) return res.status(error.status).json({ error: { code: error.code, message: error.message } });
    if (error.type === 'entity.parse.failed') return res.status(400).json({ error: { code: 'INVALID_JSON', message: 'Malformed JSON' } });
    if (error.type === 'entity.too.large') return res.status(413).json({ error: { code: 'PAYLOAD_TOO_LARGE', message: 'Request too large' } });
    if (['23505','23503','40001','40P01'].includes(error.code)) return res.status(409).json({error:{code:'CONFLICT',message:'Conflit de mise à jour'}});
    if (['23514','22001','22P02','22008'].includes(error.code)) return res.status(400).json({error:{code:'INVALID_REQUEST',message:'Données invalides'}});
    console.error('API error:', error.code || error.name); // never print sensitive request bodies, SQL parameters or identifiers
    return res.status(500).json({ error: { code: 'SERVER_ERROR', message: 'An unexpected error occurred' } });
  });
  return app;
}
module.exports = { createApp };

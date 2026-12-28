'use strict';
require('dotenv').config();
const { loadConfig } = require('./config');
const { createPool } = require('./db');
const { createApp } = require('./app');
const config = loadConfig();
const pool = createPool(config);
const server = createApp({ pool, config }).listen(config.port, process.env.HOST || '127.0.0.1', () => console.log('CHIFAA API on :' + config.port));
function shutdown() { server.close(() => pool.end().catch(() => { process.exitCode = 1; })); }
process.once('SIGTERM', shutdown);
process.once('SIGINT', shutdown);

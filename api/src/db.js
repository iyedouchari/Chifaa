'use strict';
const { Pool,types } = require('pg');
types.setTypeParser(1082, value=>value); // PostgreSQL DATE is a calendar date, not a timestamp.
function createPool(config) { return new Pool({ connectionString: config.databaseUrl, max: 10 }); }
module.exports = { createPool };

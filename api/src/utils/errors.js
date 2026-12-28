'use strict';
class ApiError extends Error {
  constructor(status, code, message) { super(message); this.status = status; this.code = code; }
}
const invalid = message => new ApiError(400, 'INVALID_REQUEST', message);
module.exports = { ApiError, invalid };

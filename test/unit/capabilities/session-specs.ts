import assert from 'node:assert/strict';
import {describe, it} from 'node:test';

import sinon from 'sinon';

import {validateChromeSession, validateResetOptions} from '../../../lib/capabilities/session.js';

describe('session capability checks', function () {
  function toLog() {
    return {warn: sinon.spy(), errorWithException: sinon.spy((e: string | Error) => new Error(String(e)))};
  }

  describe('validateChromeSession', function () {
    it('should only warn if app is provided', function () {
      const log = toLog();
      validateChromeSession({app: '/app.apk'}, log);
      sinon.assert.calledTwice(log.warn);
    });
    it('should reject a session without app', function () {
      assert.throws(() => validateChromeSession({}, toLog()), /Chrome browser sessions cannot be run/);
    });
  });

  describe('validateResetOptions', function () {
    it('should accept fullReset with app and no fullReset without it', function () {
      validateResetOptions({fullReset: true, app: '/app.apk'}, toLog());
      validateResetOptions({fullReset: false}, toLog());
    });
    it('should reject fullReset without app', function () {
      assert.throws(() => validateResetOptions({fullReset: true}, toLog()), /Full reset requires an app/);
    });
  });
});

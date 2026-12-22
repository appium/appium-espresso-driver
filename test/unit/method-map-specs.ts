import assert from 'node:assert/strict';
import {describe, it} from 'node:test';

import {EspressoDriver} from '../../lib/driver.js';

// Inherited from the Android driver, but neither this driver nor the Espresso server implements it.
// The route is deprecated in favor of `press_keycode`.
const UNSUPPORTED_ROUTES = ['POST /session/:sessionId/appium/device/keyevent: keyevent'];

describe('method maps', function () {
  const driver = new EspressoDriver() as unknown as Record<string, unknown>;

  it('should map every supported route to a driver method', function () {
    const missing: string[] = [];
    for (const [route, methods] of Object.entries(EspressoDriver.newMethodMap)) {
      for (const [httpMethod, {command}] of Object.entries(methods)) {
        if (typeof driver[command] !== 'function') {
          missing.push(`${httpMethod} ${route}: ${command}`);
        }
      }
    }
    assert.deepEqual(missing, UNSUPPORTED_ROUTES);
  });

  it('should map every execute method to a driver method', function () {
    const missing = Object.entries(EspressoDriver.executeMethodMap)
      .filter(([, {command}]) => typeof driver[command] !== 'function')
      .map(([script, {command}]) => `${script}: ${command}`);
    assert.deepEqual(missing, []);
  });
});

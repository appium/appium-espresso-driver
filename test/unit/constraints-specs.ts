import assert from 'node:assert/strict';
import {describe, it, beforeEach} from 'node:test';

import {errors} from 'appium/driver.js';

import {EspressoDriver} from '../../lib/driver.js';

describe('capability constraints', function () {
  let driver: EspressoDriver;

  beforeEach(function () {
    driver = new EspressoDriver();
  });

  function validate(caps: Record<string, unknown>): boolean {
    return driver.validateDesiredCaps({platformName: 'Android', ...caps} as any);
  }

  it('should apply the constraints inherited from the Android driver', function () {
    assert.strictEqual(validate({appPackage: 'io.appium.package'}), true);
    assert.throws(() => validate({appPackage: 42}), errors.SessionNotCreatedError);
  });

  it('should apply the Espresso-specific constraints', function () {
    assert.strictEqual(validate({systemPort: 8300}), true);
    assert.throws(() => validate({systemPort: 'fast'}), errors.SessionNotCreatedError);
  });

  it('should only accept espressoBuildConfig as a string, even if it holds JSON', function () {
    const buildConfig = {toolsVersions: {compileSdk: 36}};
    assert.strictEqual(validate({espressoBuildConfig: JSON.stringify(buildConfig)}), true);
    assert.throws(() => validate({espressoBuildConfig: buildConfig}), errors.SessionNotCreatedError);
  });
});

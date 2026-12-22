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

  function assertInvalid(caps: Record<string, unknown>, pattern: RegExp): void {
    assert.throws(
      () => validate(caps),
      (err: Error) => {
        assert.ok(err instanceof errors.SessionNotCreatedError, `${err.name} is not SessionNotCreatedError`);
        assert.match(err.message, pattern);
        return true;
      },
    );
  }

  it('should accept the Android platform', function () {
    assert.strictEqual(validate({platformName: 'Android'}), true);
  });

  it('should reject other platforms', function () {
    assertInvalid({platformName: 'iOS'}, /platformName/);
  });

  it('should require platformName', function () {
    assertInvalid({platformName: undefined}, /platformName/);
  });

  it('should keep the constraints inherited from the Android driver', function () {
    assert.strictEqual(validate({appPackage: 'io.appium.package'}), true);
    assertInvalid({appPackage: 42}, /appPackage.*string/);
  });

  for (const name of ['systemPort', 'espressoServerLaunchTimeout']) {
    it(`should only accept a number as ${name}`, function () {
      assert.strictEqual(validate({[name]: 8300}), true);
      assertInvalid({[name]: 'fast'}, new RegExp(`${name}.*number`));
    });
  }

  for (const name of [
    'forceEspressoRebuild',
    'showGradleLog',
    'skipServerInstallation',
    'disableSuppressAccessibilityService',
    'autoLaunch',
  ]) {
    it(`should only accept a boolean as ${name}`, function () {
      assert.strictEqual(validate({[name]: false}), true);
      assertInvalid({[name]: 'yes'}, new RegExp(`${name}.*boolean`));
    });
  }

  it('should only accept a path or a JSON string as espressoBuildConfig', function () {
    assert.strictEqual(validate({espressoBuildConfig: '/tmp/espresso-build-config.json'}), true);
    assert.strictEqual(validate({espressoBuildConfig: '{"toolsVersions": {"compileSdk": 36}}'}), true);
    assertInvalid({espressoBuildConfig: {toolsVersions: {compileSdk: 36}}}, /espressoBuildConfig.*string/);
  });

  for (const [name, value] of Object.entries({
    intentOptions: {action: 'android.intent.action.MAIN'},
    activityOptions: {launchDisplayId: 1},
    appLocale: {language: 'zh', country: 'CN'},
  })) {
    it(`should only accept a map as ${name}`, function () {
      assert.strictEqual(validate({[name]: value}), true);
      assertInvalid({[name]: JSON.stringify(value)}, new RegExp(`${name}.*object`));
      assertInvalid({[name]: [value]}, new RegExp(`${name}.*object`));
    });
  }
});

import assert from 'node:assert/strict';
import {describe, it} from 'node:test';

import {getStartupRetryDelay} from '../session-retry.js';

describe('emulator session startup retries', function () {
  it('should back off when the Android settings service is not ready', function () {
    const message = "Error executing adbExec. Command output: cmd: Can't find service: settings\r\n";
    assert.equal(getStartupRetryDelay(message), 10_000);
  });

  it('should back off when the Appium Settings activity is missing', function () {
    const message =
      'Error type 3\nError: Activity class {io.appium.settings/io.appium.settings.Settings} does not exist.';
    assert.equal(getStartupRetryDelay(message), 10_000);
  });

  it('should still retry previously handled startup failures immediately', function () {
    assert.equal(getStartupRetryDelay('Appium Settings app is not running'), 0);
    assert.equal(getStartupRetryDelay('android.os.DeadSystemException'), 0);
  });

  it('should not retry other missing services, activities or packages', function () {
    assert.equal(getStartupRetryDelay("cmd: Can't find service: settings_backup"), null);
    assert.equal(getStartupRetryDelay('Activity class {com.example/com.example.Settings} does not exist.'), null);
    assert.equal(
      getStartupRetryDelay('Activity class {io.appium.settings/io.appium.settings.Other} does not exist.'),
      null,
    );
    assert.equal(getStartupRetryDelay('io.appium.settings APK does not exist.'), null);
  });
});

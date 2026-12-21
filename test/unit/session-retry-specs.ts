import assert from 'node:assert/strict';
import {describe, it} from 'node:test';

import {isRetryableStartupError} from '../functional/helpers/session.js';

describe('emulator session startup retries', function () {
  it('should retry when the Android settings service is not ready', function () {
    const message = "Error executing adbExec. Command output: cmd: Can't find service: settings\r\n";
    assert.ok(isRetryableStartupError(message));
  });

  it('should retry when the Appium Settings activity is missing', function () {
    const message =
      'Error type 3\nError: Activity class {io.appium.settings/io.appium.settings.Settings} does not exist.';
    assert.ok(isRetryableStartupError(message));
  });

  it('should still retry known emulator startup failures', function () {
    assert.ok(isRetryableStartupError('Appium Settings app is not running'));
    assert.ok(isRetryableStartupError('android.os.DeadSystemException'));
  });

  it('should not retry other missing services, activities or packages', function () {
    assert.ok(!isRetryableStartupError("cmd: Can't find service: settings_backup"));
    assert.ok(!isRetryableStartupError('Activity class {com.example/com.example.Settings} does not exist.'));
    assert.ok(!isRetryableStartupError('Activity class {io.appium.settings/io.appium.settings.Other} does not exist.'));
    assert.ok(!isRetryableStartupError('io.appium.settings APK does not exist.'));
  });
});

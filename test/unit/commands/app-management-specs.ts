import assert from 'node:assert/strict';
import {describe, it, beforeEach} from 'node:test';

import {errors} from 'appium/driver.js';
import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

describe('app management commands', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;
  let waitForActivity: sinon.SinonStub;

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    // the server's StartActivity handler returns null
    command = sinon.stub().resolves(null);
    waitForActivity = sinon.stub().resolves();
    driver.espresso = {jwproxy: {command}} as any;
    driver.adb = {waitForActivity} as any;
    driver.caps = {appPackage: 'io.appium.android.apis'} as any;
  });

  describe('startActivity', function () {
    it('should reject with InvalidArgumentError "appPackage is required" when neither the argument nor caps.appPackage is set', async function () {
      driver.caps = {} as any;
      await assert.rejects(
        driver.startActivity(undefined, '.ApiDemos'),
        (err: Error) => err instanceof errors.InvalidArgumentError && err.message === 'appPackage is required',
      );
      assert.equal(command.callCount, 0);
      assert.equal(waitForActivity.callCount, 0);
    });

    it('should reject with InvalidArgumentError "appActivity is required" when appActivity is missing', async function () {
      await assert.rejects(
        driver.startActivity('io.appium.android.apis'),
        (err: Error) => err instanceof errors.InvalidArgumentError && err.message === 'appActivity is required',
      );
      assert.equal(command.callCount, 0);
      assert.equal(waitForActivity.callCount, 0);
    });

    it('should POST a relative activity qualified with the appPackage argument over caps.appPackage and wait for the same package and activity', async function () {
      driver.caps = {appPackage: 'com.example.caps'} as any;
      await driver.startActivity('io.appium.android.apis', '.ApiDemos');
      assert.deepStrictEqual(command.args, [
        [
          '/appium/device/start_activity',
          'POST',
          {appPackage: 'io.appium.android.apis', appActivity: 'io.appium.android.apis.ApiDemos'},
        ],
      ]);
      assert.deepStrictEqual(waitForActivity.args, [['io.appium.android.apis', 'io.appium.android.apis.ApiDemos']]);
    });

    it('should use caps.appPackage for qualifying and waiting when the appPackage argument is omitted', async function () {
      await driver.startActivity(undefined, '.view.Controls1');
      assert.deepStrictEqual(command.args, [
        [
          '/appium/device/start_activity',
          'POST',
          {appPackage: 'io.appium.android.apis', appActivity: 'io.appium.android.apis.view.Controls1'},
        ],
      ]);
      assert.deepStrictEqual(waitForActivity.args, [
        ['io.appium.android.apis', 'io.appium.android.apis.view.Controls1'],
      ]);
    });

    it('should use caps.appPackage when the appPackage argument is an empty string', async function () {
      await driver.startActivity('', '.ApiDemos');
      assert.deepStrictEqual(command.args, [
        [
          '/appium/device/start_activity',
          'POST',
          {appPackage: 'io.appium.android.apis', appActivity: 'io.appium.android.apis.ApiDemos'},
        ],
      ]);
      assert.deepStrictEqual(waitForActivity.args, [['io.appium.android.apis', 'io.appium.android.apis.ApiDemos']]);
    });

    it('should wait for appWaitActivity qualified with appWaitPackage when both are given', async function () {
      await driver.startActivity(
        'io.appium.android.apis',
        '.ApiDemos',
        'com.android.permissioncontroller',
        '.permission.ui.GrantPermissionsActivity',
      );
      assert.deepStrictEqual(command.args, [
        [
          '/appium/device/start_activity',
          'POST',
          {appPackage: 'io.appium.android.apis', appActivity: 'io.appium.android.apis.ApiDemos'},
        ],
      ]);
      assert.deepStrictEqual(waitForActivity.args, [
        ['com.android.permissioncontroller', 'com.android.permissioncontroller.permission.ui.GrantPermissionsActivity'],
      ]);
    });

    it('should wait for appWaitActivity qualified with appPackage when appWaitPackage is omitted', async function () {
      await driver.startActivity('io.appium.android.apis', '.ApiDemos', undefined, '.view.Controls1');
      assert.deepStrictEqual(waitForActivity.args, [
        ['io.appium.android.apis', 'io.appium.android.apis.view.Controls1'],
      ]);
    });

    it('should not wait for the activity when the start_activity request fails', async function () {
      command.rejects(new Error('Cannot start activity'));
      await assert.rejects(driver.startActivity('io.appium.android.apis', '.ApiDemos'), {
        message: 'Cannot start activity',
      });
      assert.equal(waitForActivity.callCount, 0);
    });
  });

  describe('mobileStartActivity', function () {
    it('should POST caps.appPackage and the given arguments unmodified to /appium/device/start_activity without waiting', async function () {
      // docs/reference/execute-methods.md documents these three arguments of mobile: startActivity as maps,
      // and the server's StartActivityParams declares them as Map<String, Any?>.
      // The `string` types in the TS signature of mobileStartActivity are stale.
      const locale = {language: 'fr', country: 'CA'};
      const optionalIntentArguments = {
        action: 'ACTION_VIEW',
        flags: 'ACTIVITY_NEW_TASK, ACTIVITY_CLEAR_TASK',
        className: 'io.appium.android.apis.view.Controls1',
      };
      const optionalActivityArguments = {launchDisplayId: 2};
      const result = await (driver as any).execute('mobile: startActivity', [
        {appActivity: '.view.Controls1', locale, optionalIntentArguments, optionalActivityArguments},
      ]);
      assert.equal(result, null);
      assert.deepStrictEqual(command.args, [
        [
          '/appium/device/start_activity',
          'POST',
          {
            appPackage: 'io.appium.android.apis',
            appActivity: '.view.Controls1',
            locale: {language: 'fr', country: 'CA'},
            optionalIntentArguments: {
              action: 'ACTION_VIEW',
              flags: 'ACTIVITY_NEW_TASK, ACTIVITY_CLEAR_TASK',
              className: 'io.appium.android.apis.view.Controls1',
            },
            optionalActivityArguments: {launchDisplayId: 2},
          },
        ],
      ]);
      assert.equal(waitForActivity.callCount, 0);
    });
  });
});

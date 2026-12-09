import assert from 'node:assert/strict';
import {describe, it, beforeEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

// fully qualified classes with a static getInstance() returning an IdlingResource, see IdlingResourcesParams
const CLASS_NAMES =
  'io.appium.android.apis.idling.NetworkIdlingResource,io.appium.android.apis.idling.DatabaseIdlingResource';

describe('idling resources commands', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;

  async function execute(script: string, args?: Record<string, any>): Promise<any> {
    return await (driver as any).execute(script, args ? [args] : []);
  }

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    command = sinon.stub();
    driver.espresso = {jwproxy: {command}} as any;
  });

  describe('mobileRegisterIdlingResources', function () {
    it('should POST {classNames} to /appium/execute_mobile/register_idling_resources for mobile: registerIdlingResources', async function () {
      command.resolves(null);
      assert.equal(await execute('mobile: registerIdlingResources', {classNames: CLASS_NAMES}), null);
      assert.deepStrictEqual(command.args, [
        ['/appium/execute_mobile/register_idling_resources', 'POST', {classNames: CLASS_NAMES}],
      ]);
    });
  });

  describe('mobileUnregisterIdlingResources', function () {
    it('should POST {classNames} to /appium/execute_mobile/unregister_idling_resources for mobile: unregisterIdlingResources', async function () {
      command.resolves(null);
      assert.equal(await execute('mobile: unregisterIdlingResources', {classNames: CLASS_NAMES}), null);
      assert.deepStrictEqual(command.args, [
        ['/appium/execute_mobile/unregister_idling_resources', 'POST', {classNames: CLASS_NAMES}],
      ]);
    });
  });

  describe('mobileListIdlingResources', function () {
    it('should GET /appium/execute_mobile/list_idling_resources without a payload and return the class names', async function () {
      command.resolves([
        'androidx.test.espresso.idling.CountingIdlingResource',
        'androidx.test.espresso.idling.net.UriIdlingResource',
      ]);
      assert.deepStrictEqual(await execute('mobile: listIdlingResources'), [
        'androidx.test.espresso.idling.CountingIdlingResource',
        'androidx.test.espresso.idling.net.UriIdlingResource',
      ]);
      assert.deepStrictEqual(command.args, [['/appium/execute_mobile/list_idling_resources', 'GET']]);
    });
  });

  describe('mobileWaitForUIThread', function () {
    it('should POST /appium/execute_mobile/ui_thread_sync without a payload for mobile: waitForUIThread', async function () {
      command.resolves(null);
      assert.equal(await execute('mobile: waitForUIThread'), null);
      assert.deepStrictEqual(command.args, [['/appium/execute_mobile/ui_thread_sync', 'POST']]);
    });
  });
});

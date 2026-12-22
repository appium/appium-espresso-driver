import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('misc commands', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;

  async function execute(script: string, args: Record<string, any> = {}): Promise<any> {
    return await (driver as any).execute(script, [args]);
  }

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    command = sandbox.stub().resolves('ok');
    driver.espresso = {jwproxy: {command}} as any;
  });

  afterEach(function () {
    sandbox.restore();
  });

  describe('mobile: pressKey', function () {
    it('should press a key code', async function () {
      await execute('mobile: pressKey', {keycode: 66, metastate: 1, flags: 2});
      assert.deepEqual(command.firstCall.args, [
        '/appium/device/press_keycode',
        'POST',
        {keycode: 66, metastate: 1, flags: 2},
      ]);
    });

    it('should long press a key code', async function () {
      await execute('mobile: pressKey', {keycode: 66, metastate: 1, flags: 2, isLongPress: true});
      assert.deepEqual(command.firstCall.args, [
        '/appium/device/long_press_keycode',
        'POST',
        {keycode: 66, metastate: 1, flags: 2},
      ]);
    });
  });

  it('should get the device info', async function () {
    command.resolves({apiVersion: '34'});
    assert.deepEqual(await execute('mobile: deviceInfo'), {apiVersion: '34'});
    assert.deepEqual(command.firstCall.args, ['/appium/device/info', 'GET']);
  });

  it('should get the display density', async function () {
    command.resolves(420);
    assert.equal(await driver.getDisplayDensity(), 420);
    assert.deepEqual(command.firstCall.args.slice(0, 2), ['/appium/device/display_density', 'GET']);
  });

  it('should shake the device', async function () {
    await execute('mobile: shake', {durationMs: 2000});
    assert.deepEqual(command.firstCall.args, ['/appium/execute_mobile/shake', 'POST', {durationMs: 2000}]);
  });

  describe('mobile: isToastVisible', function () {
    it('should ask the server for the toast', async function () {
      command.resolves(true);
      assert.equal(await execute('mobile: isToastVisible', {text: 'Saved.*', isRegexp: true}), true);
      assert.deepEqual(command.firstCall.args, [
        '/appium/execute_mobile/is_toast_displayed',
        'POST',
        {text: 'Saved.*', isRegexp: true},
      ]);
    });

    it('should reject a missing text', async function () {
      await assert.rejects(driver.mobileIsToastVisible(null as any), {name: 'InvalidArgumentError', message: /text/});
      assert.equal(command.called, false);
    });
  });

  describe('mobile: backdoor', function () {
    const methods = [{name: 'reset', args: []}];

    it('should send the element as targetElement', async function () {
      await execute('mobile: backdoor', {target: 'element', methods, elementId: 'el1'});
      assert.deepEqual(command.firstCall.args, [
        '/appium/execute_mobile/backdoor',
        'POST',
        {target: 'element', methods, targetElement: 'el1'},
      ]);
    });

    it('should require an element for the element target', async function () {
      await assert.rejects(execute('mobile: backdoor', {target: 'element', methods}), {
        name: 'InvalidArgumentError',
        message: /elementId/,
      });
      assert.equal(command.called, false);
    });

    it('should not require an element for other targets', async function () {
      await execute('mobile: backdoor', {target: 'activity', methods});
      assert.equal(command.firstCall.args[2].target, 'activity');
    });
  });

  it('should proxy UiAutomator actions', async function () {
    await execute('mobile: uiautomator', {strategy: 'textContains', locator: 'Ok', action: 'click', index: 1});
    assert.deepEqual(command.firstCall.args, [
      '/appium/execute_mobile/uiautomator',
      'POST',
      {strategy: 'textContains', locator: 'Ok', index: 1, action: 'click'},
    ]);
  });

  it('should get the UiAutomator page source', async function () {
    command.resolves('<hierarchy/>');
    assert.equal(await execute('mobile: uiautomatorPageSource'), '<hierarchy/>');
    assert.deepEqual(command.firstCall.args, ['/appium/execute_mobile/uiautomator_page_source', 'GET']);
  });

  describe('settings', function () {
    it('should update the driver settings and send them to the server', async function () {
      const update = sandbox.stub(driver.settings, 'update').resolves();
      await driver.updateSettings({ignoreUnimportantViews: true});
      assert.equal(update.calledOnceWithExactly({ignoreUnimportantViews: true}), true);
      assert.deepEqual(command.firstCall.args, [
        '/appium/settings',
        'POST',
        {settings: {ignoreUnimportantViews: true}},
      ]);
    });

    it('should only warn when the server rejects the settings', async function () {
      sandbox.stub(driver.settings, 'update').resolves();
      const warn = sandbox.stub(driver.log, 'warn');
      command.rejects(new Error('unknown setting'));
      await driver.updateSettings({foo: 'bar'});
      assert.match(warn.firstCall.args[0], /unknown setting/);
    });

    it('should reject an unsupported elementsCacheOverflowPolicy without applying the settings', async function () {
      const update = sandbox.stub(driver.settings, 'update').resolves();
      for (const value of ['grow', true, '']) {
        await assert.rejects(
          driver.updateSettings({elementsCacheOverflowPolicy: value}),
          /must be one of 'truncate', 'throw'/,
        );
      }
      assert.equal(update.called, false);
      assert.equal(command.called, false);
    });

    it('should accept a supported elementsCacheOverflowPolicy regardless of the case', async function () {
      sandbox.stub(driver.settings, 'update').resolves();
      await driver.updateSettings({elementsCacheOverflowPolicy: 'THROW'});
      assert.deepEqual(command.firstCall.args, [
        '/appium/settings',
        'POST',
        {settings: {elementsCacheOverflowPolicy: 'THROW'}},
      ]);
    });

    it('should merge server settings over driver settings', async function () {
      sandbox.stub(driver.settings, 'getSettings').returns({driver: 'espresso', shared: 'driver'} as any);
      command.resolves({shared: 'server', serverOnly: 1});
      assert.deepEqual(await driver.getSettings(), {driver: 'espresso', shared: 'server', serverOnly: 1});
      assert.deepEqual(command.firstCall.args, ['/appium/settings', 'GET']);
    });
  });
});

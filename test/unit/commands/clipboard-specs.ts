import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('clipboard commands', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    command = sandbox.stub().resolves('ok');
    driver.espresso = {jwproxy: {command}} as any;
  });

  afterEach(function () {
    sandbox.restore();
  });

  describe('getClipboard', function () {
    let getApiLevel: sinon.SinonStub;
    let getClipboard: sinon.SinonStub;

    beforeEach(function () {
      getApiLevel = sandbox.stub();
      getClipboard = sandbox.stub().resolves('ZnJvbS1zZXR0aW5ncw==');
      driver.adb = {getApiLevel} as any;
      sandbox.stub(driver, 'settingsApp').get(() => ({getClipboard}));
    });

    it('should read the clipboard through the server below API 29', async function () {
      getApiLevel.resolves(28);
      command.resolves('ZnJvbS1zZXJ2ZXI=');
      assert.equal(await (driver as any).execute('mobile: getClipboard', [{}]), 'ZnJvbS1zZXJ2ZXI=');
      assert.deepEqual(command.firstCall.args, ['/appium/device/get_clipboard', 'POST', {}]);
      assert.equal(getClipboard.called, false);
    });

    it('should read the clipboard through the settings app from API 29', async function () {
      getApiLevel.resolves(29);
      assert.equal(await driver.getClipboard(), 'ZnJvbS1zZXR0aW5ncw==');
      assert.equal(command.called, false);
    });
  });

  it('should set the clipboard through the server', async function () {
    await (driver as any).execute('mobile: setClipboard', [
      {content: 'aGk=', contentType: 'plaintext', label: 'greeting'},
    ]);
    assert.deepEqual(command.firstCall.args, [
      '/appium/device/set_clipboard',
      'POST',
      {content: 'aGk=', contentType: 'plaintext', label: 'greeting'},
    ]);
  });
});

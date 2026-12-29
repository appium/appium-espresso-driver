import assert from 'node:assert/strict';
import {afterEach, describe, it} from 'node:test';

import sinon from 'sinon';

import {DeviceClaim} from '../../lib/device-claim.js';
import {EspressoDriver} from '../../lib/driver.js';

describe('Espresso device ownership', function () {
  const caps = {firstMatch: [{}], alwaysMatch: {platformName: 'Android', 'appium:systemPort': 8301}};
  const sandbox = sinon.createSandbox();
  const drivers: EspressoDriver[] = [];

  function makeDriver(udid = 'emulator-5554') {
    const driver = new EspressoDriver({} as any, false);
    drivers.push(driver);
    sandbox.stub(driver, 'getDeviceInfoFromCaps').resolves({udid, emPort: 5554});
    const adb = {
      getApiLevel: sandbox.stub().resolves(27),
      stopLogcat: sandbox.stub().resolves(),
      removePortForward: sandbox.stub().resolves(),
    };
    const create = sandbox.stub(driver, 'createADB').resolves(adb as any);
    sandbox.stub(driver, 'mobileIsMediaProjectionRecordingRunning').resolves(false);
    const start = sandbox.stub(driver, 'startEspressoSession').resolves();
    return {driver, adb, create, start};
  }

  afterEach(async function () {
    for (const driver of drivers.splice(0)) {
      if (driver.sessionId) {
        await driver.deleteSession();
      }
    }
    sandbox.restore();
  });

  it('waits for the replaced startup to release its port before preparing the next session', async function () {
    const first = makeDriver();
    const second = makeDriver();
    const started = Promise.withResolvers<void>();
    const resume = Promise.withResolvers<void>();
    first.start.callsFake(async () => {
      started.resolve();
      await resume.promise;
    });
    const old = assert.rejects(first.driver.createSession(caps), /replaced by a newer one/);
    await started.promise;
    const latest = second.driver.createSession(caps);
    await new Promise((resolve) => setImmediate(resolve));
    sinon.assert.notCalled(first.adb.removePortForward);
    sinon.assert.notCalled(second.create);
    resume.resolve();
    const [, [id]] = await Promise.all([old, latest]);
    assert.equal(first.driver.sessionId, null);
    assert.equal(second.driver.sessionId, id);
    sinon.assert.calledOnce(first.adb.removePortForward);
    sinon.assert.callOrder(first.adb.removePortForward, second.create, second.start);
  });

  it('shuts down an active session before starting its replacement', async function () {
    const first = makeDriver();
    const second = makeDriver();
    const shutdown = sandbox.spy(first.driver, 'startUnexpectedShutdown');
    await first.driver.createSession(caps);
    await second.driver.createSession(caps);
    sinon.assert.callOrder(shutdown, first.adb.removePortForward, second.create);
    assert.equal(first.driver.sessionId, null);
  });

  it('allows retry if shutdown failed before teardown started', async function () {
    const first = makeDriver();
    const failed = makeDriver();
    const retry = makeDriver();
    await first.driver.createSession(caps);
    const shutdown = sandbox.spy(first.driver, 'startUnexpectedShutdown');
    first.driver.eventEmitter.once('onUnexpectedShutdown', () => {
      throw new Error('shutdown failed');
    });
    await assert.rejects(failed.driver.createSession(caps), /shutdown failed/);
    sinon.assert.notCalled(failed.create);
    await retry.driver.createSession(caps);
    sinon.assert.calledTwice(shutdown);
    assert.equal(first.driver.sessionId, null);
    sinon.assert.callOrder(first.adb.removePortForward, retry.create);
  });

  it('stops WebView and Espresso before handing the device to the next session', async function () {
    const first = makeDriver();
    const second = makeDriver();
    await first.driver.createSession(caps);
    const stop = sandbox.stub().resolves();
    const deleteSession = sandbox.stub().resolves();
    first.driver.espresso = {deleteSession, proxyReqRes: sandbox.stub(), proxyCommand: sandbox.stub()} as any;
    first.driver.sessionChromedrivers.webview = {stop, removeAllListeners: sandbox.stub()} as any;
    first.driver.jwpProxyActive = true;
    await second.driver.createSession(caps);
    sinon.assert.callOrder(stop, deleteSession, first.adb.removePortForward, second.create);
    sinon.assert.calledOnce(deleteSession);
  });

  it('cleans up host resources once even when device teardown fails', async function () {
    const {driver, adb} = makeDriver();
    await driver.createSession(caps);
    adb.getApiLevel.rejects(new Error('device offline'));
    driver.espresso = {deleteSession: sandbox.stub().resolves()} as any;
    driver.sessionChromedrivers.webview = {} as any;
    const stop = sandbox.stub(driver, 'stopChromedriverProxies').resolves();
    await Promise.all([
      assert.rejects(driver.deleteSession(), /device offline/),
      assert.rejects(driver.deleteSession(), /device offline/),
    ]);
    assert.equal(driver.sessionId, null);
    sinon.assert.calledOnce(stop);
    sinon.assert.calledOnce(adb.stopLogcat);
    sinon.assert.calledOnce(adb.removePortForward);
    sinon.assert.callOrder(stop, adb.stopLogcat, adb.removePortForward);
  });

  it('lets a third request supersede a waiter without bypassing a pending teardown', async function () {
    const first = makeDriver();
    const middle = makeDriver();
    const last = makeDriver();
    const cleanup = Promise.withResolvers<void>();
    await first.driver.createSession(caps);
    first.adb.removePortForward.returns(cleanup.promise);
    const teardown = first.driver.deleteSession();
    const rejected = assert.rejects(middle.driver.createSession(caps), /replaced/);
    const latest = last.driver.createSession(caps);
    await rejected;
    sinon.assert.notCalled(middle.create);
    sinon.assert.notCalled(last.create);
    cleanup.resolve();
    await Promise.all([teardown, latest]);
    sinon.assert.calledOnce(last.start);
  });

  it('keeps different devices and ADB servers independent', async function () {
    const first = makeDriver();
    const other = makeDriver('emulator-5556');
    const remote = makeDriver();
    const modern = makeDriver();
    await Promise.all([
      first.driver.createSession(caps),
      other.driver.createSession(caps),
      modern.driver.createSession({...caps, alwaysMatch: {...caps.alwaysMatch, 'appium:adbHost': 'modern'}}),
      remote.driver.createSession({...caps, alwaysMatch: {...caps.alwaysMatch, 'appium:remoteAdbHost': 'other'}}),
    ]);
    assert.ok(drivers.every((driver) => driver.sessionId));
  });

  it('fails closed on timeout and keeps the original owner visible to subsequent requests', async function () {
    const makeClaim = () => new DeviceClaim('busy', undefined, 5037, sandbox.stub().resolves());
    const owner = makeClaim();
    await owner.waitForDevice();
    owner.beginSetup();
    try {
      for (let i = 0; i < 2; i++) {
        const next = makeClaim();
        try {
          await assert.rejects(next.waitForDevice(10), /Timed out/);
          assert.equal(next.beginTeardown(), false);
        } finally {
          next.release();
        }
      }
      assert.throws(() => owner.activate(), /replaced/);
    } finally {
      owner.release();
    }
  });
});

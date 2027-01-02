import assert from 'node:assert/strict';
import {afterEach, describe, it} from 'node:test';

import sinon from 'sinon';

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
      isAppInstalled: sandbox.stub().resolves(false),
      getApiLevel: sandbox.stub().resolves(27),
      stopLogcat: sandbox.stub().resolves(),
      removePortForward: sandbox.stub().resolves(),
      setDefaultHiddenApiPolicy: sandbox.stub().resolves(),
    };
    const create = sandbox.stub(driver, 'createADB').resolves(adb as any);
    sandbox.stub(driver, 'mobileIsMediaProjectionRecordingRunning').resolves(false);
    const start = sandbox.stub(driver, 'startEspressoSession').callsFake(async () => {
      driver.forwardedSystemPort = 8301;
    });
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

  it('allows startup to finish before replacing the session', async function () {
    const first = makeDriver();
    const second = makeDriver();
    const started = Promise.withResolvers<void>();
    const resume = Promise.withResolvers<void>();
    first.start.callsFake(async () => {
      first.driver.forwardedSystemPort = 8301;
      started.resolve();
      await resume.promise;
    });
    const old = first.driver.createSession(caps);
    await started.promise;
    const latest = second.driver.createSession(caps);
    await new Promise((resolve) => setImmediate(resolve));
    sinon.assert.notCalled(first.adb.removePortForward);
    sinon.assert.notCalled(second.start);
    resume.resolve();
    const [, [id]] = await Promise.all([old, latest]);
    assert.equal(first.driver.sessionId, null);
    assert.equal(second.driver.sessionId, id);
    sinon.assert.calledOnce(first.adb.removePortForward);
    sinon.assert.callOrder(first.adb.removePortForward, second.start);
  });

  it('shuts down an active session before starting its replacement', async function () {
    const first = makeDriver();
    const second = makeDriver();
    const shutdown = sandbox.spy(first.driver, 'startUnexpectedShutdown');
    await first.driver.createSession(caps);
    await second.driver.createSession(caps);
    sinon.assert.callOrder(shutdown, first.adb.removePortForward, second.start);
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
    sinon.assert.notCalled(failed.start);
    await retry.driver.createSession(caps);
    sinon.assert.calledTwice(shutdown);
    assert.equal(first.driver.sessionId, null);
    sinon.assert.callOrder(first.adb.removePortForward, retry.start);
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
    sinon.assert.callOrder(stop, deleteSession, first.adb.removePortForward, second.start);
    sinon.assert.calledOnce(deleteSession);
  });

  it('finishes cleanup before handing over the device if a recording check fails', async function () {
    const owner = makeDriver();
    const next = makeDriver();
    await owner.driver.createSession(caps);
    // The first version which supports media projection recordings
    owner.adb.getApiLevel.resolves(29);
    const check = owner.driver.mobileIsMediaProjectionRecordingRunning as sinon.SinonStub;
    check.rejects(new Error('recording unavailable'));
    await next.driver.createSession(caps);
    sinon.assert.callOrder(check, owner.adb.setDefaultHiddenApiPolicy, owner.adb.removePortForward, next.start);
    assert.equal(owner.driver.sessionId, null);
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

  it('queues three requests in order without bypassing a pending teardown', async function () {
    const first = makeDriver();
    const middle = makeDriver();
    const last = makeDriver();
    const cleanup = Promise.withResolvers<void>();
    await first.driver.createSession(caps);
    first.adb.removePortForward.returns(cleanup.promise);
    const teardown = first.driver.deleteSession();
    const queued = middle.driver.createSession(caps);
    const latest = last.driver.createSession(caps);
    await new Promise((resolve) => setImmediate(resolve));
    sinon.assert.notCalled(middle.start);
    sinon.assert.notCalled(last.start);
    cleanup.resolve();
    await Promise.all([teardown, queued, latest]);
    sinon.assert.callOrder(middle.start, middle.adb.removePortForward, last.start);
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

  it('checks the deadline again if cleanup finishes before the timeout callback runs', async function () {
    const owner = makeDriver();
    const next = makeDriver();
    await owner.driver.createSession(caps);
    const clock = sandbox.useFakeTimers({toFake: ['performance']});
    owner.adb.removePortForward.callsFake(async () => {
      clock.tick(15000);
    });
    await assert.rejects(next.driver.createSession(caps), /Timed out after 15000ms/);
    sinon.assert.notCalled(next.start);
    sinon.assert.notCalled(next.adb.removePortForward);
    assert.equal(next.driver.sessionId, null);
  });

  it('removes an expired waiter without shutting down the starting session', async function () {
    const owner = makeDriver();
    const next = makeDriver();
    const started = Promise.withResolvers<void>();
    const resume = Promise.withResolvers<void>();
    owner.start.callsFake(async () => {
      started.resolve();
      await resume.promise;
    });
    const first = owner.driver.createSession(caps);
    await started.promise;
    const clock = sandbox.useFakeTimers({toFake: ['performance', 'setTimeout', 'clearTimeout']});
    try {
      const pending = assert.rejects(next.driver.createSession(caps), /Timed out after 15000ms/);
      await new Promise((resolve) => setImmediate(resolve));
      await clock.tickAsync(15000);
      await pending;
    } finally {
      resume.resolve();
    }
    const [id] = await first;
    await new Promise((resolve) => setImmediate(resolve));
    assert.equal(owner.driver.sessionId, id);
    sinon.assert.notCalled(next.start);
    sinon.assert.notCalled(next.adb.removePortForward);
  });

  it('rejects fullReset without an app before replacing the installed app session', async function () {
    const owner = makeDriver();
    const next = makeDriver();
    next.adb.isAppInstalled.resolves(true);
    const [id] = await owner.driver.createSession(caps);
    next.start.callsFake(async () => await next.driver.initAUT());
    await assert.rejects(
      next.driver.createSession({
        ...caps,
        alwaysMatch: {...caps.alwaysMatch, 'appium:appPackage': 'io.appium.example', 'appium:fullReset': true},
      }),
      /Full reset requires an app/,
    );
    assert.equal(owner.driver.sessionId, id);
    sinon.assert.notCalled(next.start);
    sinon.assert.notCalled(owner.adb.removePortForward);
    sinon.assert.notCalled(next.adb.removePortForward);
  });

  it('keeps the owner when the requested app is missing', async function () {
    const owner = makeDriver();
    const next = makeDriver();
    const [id] = await owner.driver.createSession(caps);
    await assert.rejects(
      next.driver.createSession({
        ...caps,
        alwaysMatch: {...caps.alwaysMatch, 'appium:appPackage': 'io.appium.missing'},
      }),
      /Could not find the package/,
    );
    assert.equal(owner.driver.sessionId, id);
    sinon.assert.notCalled(next.adb.removePortForward);
  });

  it('does not propagate an old session cleanup failure after release', async function () {
    const owner = makeDriver();
    const next = makeDriver();
    await owner.driver.createSession(caps);
    owner.adb.getApiLevel.rejects(new Error('old session failed'));
    await next.driver.createSession(caps);
    sinon.assert.callOrder(owner.adb.removePortForward, next.start);
  });

  it('shares 15 seconds across startup and cleanup of the previous session', async function () {
    const owner = makeDriver();
    const next = makeDriver();
    const started = Promise.withResolvers<void>();
    const resume = Promise.withResolvers<void>();
    const cleaning = Promise.withResolvers<void>();
    const finish = Promise.withResolvers<void>();
    owner.start.callsFake(async () => {
      owner.driver.forwardedSystemPort = 8301;
      started.resolve();
      await resume.promise;
    });
    owner.adb.removePortForward.callsFake(async () => {
      cleaning.resolve();
      await finish.promise;
    });
    const first = owner.driver.createSession(caps);
    await started.promise;
    const clock = sandbox.useFakeTimers({toFake: ['performance', 'setTimeout', 'clearTimeout']});
    let expired = false;
    const rejected = assert.rejects(next.driver.createSession(caps), /Timed out after 15000ms/).then(() => {
      expired = true;
    });
    try {
      await new Promise((resolve) => setImmediate(resolve));
      await clock.tickAsync(10000);
      resume.resolve();
      await first;
      await cleaning.promise;
      await clock.tickAsync(4999);
      assert.equal(expired, false);
      await clock.tickAsync(1);
      assert.equal(expired, true);
      await rejected;
      sinon.assert.notCalled(next.start);
    } finally {
      resume.resolve();
      finish.resolve();
      await owner.driver.deleteSession();
    }
  });
});

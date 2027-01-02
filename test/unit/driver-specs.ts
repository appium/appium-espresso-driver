import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import {ADB} from 'appium-adb';
import {AndroidDriver} from 'appium-android-driver';
import sinon from 'sinon';

import {EspressoDriver} from '../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('driver', function () {
  afterEach(function () {
    sandbox.restore();
  });

  describe('deleteSession', function () {
    let driver: EspressoDriver;
    beforeEach(function () {
      driver = new EspressoDriver({} as any, false);
      driver.adb = new ADB();
      driver.caps = {} as any;
      sandbox.stub(driver.adb, 'stopLogcat');
    });
    it('should stop an active screen recording and delete it without pulling it from the device', async function () {
      const records = ['/sdcard/first.mp4', '/sdcard/second.mp4'];
      const recordingProcess = {isRunning: true, stop: sandbox.stub().resolves()};
      driver._screenRecordingProperties = {
        records,
        recordingProcess,
        stopped: false,
      } as unknown as typeof driver._screenRecordingProperties;
      let isRecording = true;
      const deleted: string[] = [];
      sandbox.stub(driver, 'mobileIsMediaProjectionRecordingRunning').resolves(false);
      sandbox.stub(driver.adb, 'getApiLevel').resolves(27);
      sandbox.stub(driver.adb, 'getProcessIdsByName').callsFake(async () => (isRecording ? [42] : []));
      const pull = sandbox.stub(driver.adb, 'pull').resolves();
      sandbox.stub(driver.adb, 'shell').callsFake(async (cmd) => {
        if (cmd[0] === 'kill') {
          isRecording = false;
        } else if (cmd[0] === 'rm') {
          deleted.push(...records.filter((record) => cmd.includes(record)));
        }
        return '';
      });

      await driver.deleteSession();
      assert.equal(isRecording, false);
      sinon.assert.calledOnce(recordingProcess.stop);
      assert.deepEqual(deleted, records);
      sinon.assert.notCalled(pull);
    });

    it('should stop a media projection recording without pulling it from the device', async function () {
      let isRunning = true;
      sandbox.stub(driver.adb, 'getApiLevel').resolves(29);
      sandbox.stub(driver.adb, 'setDefaultHiddenApiPolicy').resolves();
      sandbox.stub(driver.adb, 'ls').resolves(['recording.mp4']);
      const pull = sandbox.stub(driver.adb, 'pull').resolves();
      sandbox.stub(driver.adb, 'shell').callsFake(async (cmd) => {
        if (cmd[0] === 'am') {
          isRunning = false;
        }
        // The output of dumpsys includes the name of the service if it is running
        return cmd[0] === 'dumpsys' && isRunning ? cmd.at(-1)! : '';
      });

      await driver.deleteSession();
      assert.equal(isRunning, false);
      sinon.assert.notCalled(pull);
    });

    it('should log if a media projection recording cannot be stopped', async function () {
      sandbox.stub(driver, 'mobileIsMediaProjectionRecordingRunning').resolves(true);
      sandbox.stub(driver.settingsApp, 'makeMediaProjectionRecorder').returns({
        stop: sandbox.stub().rejects(new Error('still running')),
      } as unknown as ReturnType<typeof driver.settingsApp.makeMediaProjectionRecorder>);
      sandbox.stub(driver.adb, 'getApiLevel').resolves(29);
      sandbox.stub(driver.adb, 'setDefaultHiddenApiPolicy').resolves();
      const warn = sandbox.spy(driver.log, 'warn');

      await driver.deleteSession();
      sinon.assert.calledWithMatch(warn, /still running/);
    });

    it('should not log a warning if the device does not support media projection recordings', async function () {
      sandbox.stub(driver.adb, 'getApiLevel').resolves(28);
      sandbox.stub(driver.adb, 'setDefaultHiddenApiPolicy').resolves();
      const check = sandbox.stub(driver, 'mobileIsMediaProjectionRecordingRunning').resolves(false);
      const warn = sandbox.spy(driver.log, 'warn');

      await driver.deleteSession();
      sinon.assert.notCalled(check);
      sinon.assert.notCalled(warn);
    });

    it('should call setDefaultHiddenApiPolicy', async function () {
      sandbox.stub(driver.adb, 'getApiLevel').resolves(28);
      const setDefaultHiddenApiPolicyStub = sandbox.stub(driver.adb, 'setDefaultHiddenApiPolicy');
      await driver.deleteSession();
      assert.strictEqual(setDefaultHiddenApiPolicyStub.calledOnce, true);
    });
    it('should not call setDefaultHiddenApiPolicy', async function () {
      sandbox.stub(driver.adb, 'getApiLevel').resolves(27);
      const setDefaultHiddenApiPolicyStub = sandbox.stub(driver.adb, 'setDefaultHiddenApiPolicy');
      await driver.deleteSession();
      assert.strictEqual(setDefaultHiddenApiPolicyStub.calledOnce, false);
    });
  });

  describe('#getProxyAvoidList', function () {
    let driver: EspressoDriver;
    describe('nativeWebScreenshot', function () {
      let proxyAvoidList: Array<[string, RegExp]>;
      const nativeWebScreenshotFilter = (item: [string, RegExp]) =>
        item[0] === 'GET' && item[1].test('/session/xxx/screenshot/');
      beforeEach(function () {
        driver = new EspressoDriver({} as any, false);
        driver.caps = {appPackage: 'io.appium.package', appActivity: '.MainActivity'} as any;
        driver.opts = {autoLaunch: false, skipUnlock: true, systemPort: 30000} as any;
        driver.chromedriver = true as any;
        sandbox.stub(driver, 'initEspressoServer');
        sandbox.stub(driver, 'initAUT');
        sandbox.stub(driver, 'startEspressoSession');
        sandbox.stub(driver, 'getDeviceInfoFromCaps').callsFake(function () {
          return Promise.resolve({udid: '1', emPort: 8888});
        });
        sandbox.stub(driver, 'createADB').callsFake(function () {
          return Promise.resolve({
            getDevicesWithRetry: () => [{udid: 'emulator-1234'}],
            getPortFromEmulatorString: () => 1234,
            setDeviceId: () => {},
            setEmulatorPort: () => {},
            isAppInstalled: () => true,
            getApiLevel: () => Promise.resolve(28),
            forceStop: () => {},
            stopLogcat: () => {},
            setDefaultHiddenApiPolicy: () => {},
          } as any);
        });
      });

      it('should proxy screenshot if nativeWebScreenshot is off on chromedriver mode', async function () {
        await driver.createSession({
          firstMatch: [{}],
          alwaysMatch: {
            platformName: 'Android',
            'appium:deviceName': 'device',
            'appium:appPackage': driver.caps.appPackage,
            'appium:nativeWebScreenshot': false,
          },
        } as any);
        proxyAvoidList = driver.getProxyAvoidList(driver.sessionId).filter(nativeWebScreenshotFilter);
        assert.strictEqual(proxyAvoidList.length, 0);
      });
      it('should not proxy screenshot if nativeWebScreenshot is on on chromedriver mode', async function () {
        await driver.createSession({
          firstMatch: [{}],
          alwaysMatch: {
            platformName: 'Android',
            'appium:deviceName': 'device',
            'appium:appPackage': driver.caps.appPackage,
            'appium:nativeWebScreenshot': true,
          },
        } as any);
        proxyAvoidList = driver.getProxyAvoidList(driver.sessionId).filter(nativeWebScreenshotFilter);
        assert.ok(proxyAvoidList.length > 0);
      });
    });
  });

  describe('command overrides', function () {
    it('should expose commands as prototype methods', function () {
      for (const name of [
        'mobileGetDeviceInfo',
        'mobileSwipe',
        'getScreenshot',
        'getDisplayDensity',
        'startEspressoSession',
      ]) {
        assert.strictEqual(Object.hasOwn(new EspressoDriver({} as any, false), name), false, name);
        assert.strictEqual(Object.hasOwn(EspressoDriver.prototype, name), true, name);
      }
    });
    it('should keep the base implementation reachable via super', function () {
      assert.notStrictEqual(EspressoDriver.prototype.getDisplayDensity, AndroidDriver.prototype.getDisplayDensity);
      assert.strictEqual(Object.getPrototypeOf(EspressoDriver.prototype), AndroidDriver.prototype);
    });
    it('should allow descendants to override a command and call super', async function () {
      class CustomDriver extends EspressoDriver {
        override async mobileGetDeviceInfo() {
          const info = await super.mobileGetDeviceInfo();
          return {...info, model: `custom:${info.model}`};
        }
      }
      const driver = new CustomDriver({} as any, false);
      driver.espresso = {jwproxy: {command: sandbox.stub().resolves({model: 'Pixel'})}} as any;
      assert.strictEqual((await driver.mobileGetDeviceInfo()).model, 'custom:Pixel');
    });
  });

  describe('#initEspressoServer', function () {
    function createConfiguredDriver(): EspressoDriver {
      const driver = new EspressoDriver({} as any, false);
      driver.adb = new ADB();
      driver.caps = {} as any;
      driver.opts = {
        systemPort: 8300,
        tmpDir: '/tmp',
        appPackage: 'io.appium.package',
      } as any;
      return driver;
    }

    it('should use the host returned by getAdbHost()', function () {
      const driver = createConfiguredDriver();
      const getAdbHostStub = sandbox.stub(driver, 'getAdbHost').returns('192.168.1.50');
      driver.initEspressoServer();
      assert.strictEqual(getAdbHostStub.calledOnce, true);
      assert.strictEqual(driver.espresso.host, '192.168.1.50');
      assert.strictEqual(driver.espresso.jwproxy.server, '192.168.1.50');
    });

    it('should fall back to 127.0.0.1 when getAdbHost() returns undefined', function () {
      const driver = createConfiguredDriver();
      sandbox.stub(driver, 'getAdbHost').returns(undefined);
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.host, '127.0.0.1');
      assert.strictEqual(driver.espresso.jwproxy.server, '127.0.0.1');
    });

    it('should fall back to 127.0.0.1 when getAdbHost() returns an empty string', function () {
      const driver = createConfiguredDriver();
      sandbox.stub(driver, 'getAdbHost').returns('');
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.host, '127.0.0.1');
      assert.strictEqual(driver.espresso.jwproxy.server, '127.0.0.1');
    });
  });
});

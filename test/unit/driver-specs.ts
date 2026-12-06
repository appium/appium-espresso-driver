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
    function createConfiguredDriver(initialOpts: Record<string, unknown> = {}): EspressoDriver {
      const driver = new EspressoDriver(initialOpts as any, false);
      driver.adb = new ADB();
      driver.caps = {} as any;
      driver.opts = {
        ...initialOpts,
        systemPort: 8300,
        tmpDir: '/tmp',
        appPackage: 'io.appium.package',
      } as any;
      return driver;
    }

    it('should use adbHost when set in capabilities', function () {
      const driver = createConfiguredDriver();
      driver.caps.adbHost = '192.168.1.50';
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.host, '192.168.1.50');
      assert.strictEqual(driver.espresso.jwproxy.server, '192.168.1.50');
    });

    it('should prefer adbHost over remoteAdbHost when both are set', function () {
      const driver = createConfiguredDriver();
      driver.caps.adbHost = '192.168.1.50';
      driver.caps.remoteAdbHost = '10.0.0.2';
      driver.opts.remoteAdbHost = '10.0.0.2';
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.host, '192.168.1.50');
      assert.strictEqual(driver.espresso.jwproxy.server, '192.168.1.50');
    });

    it('should fall back to remoteAdbHost when adbHost is unset or empty', function () {
      const driver = createConfiguredDriver();
      driver.caps.adbHost = '';
      driver.opts.remoteAdbHost = '10.0.0.2';
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.host, '10.0.0.2');
      assert.strictEqual(driver.espresso.jwproxy.server, '10.0.0.2');
    });

    it('should resolve adbHost from initialOpts when session caps omit it', function () {
      const driver = createConfiguredDriver({adbHost: '192.168.1.99'});
      delete driver.opts.adbHost;
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.host, '192.168.1.99');
      assert.strictEqual(driver.espresso.jwproxy.server, '192.168.1.99');
    });

    it('should default to 127.0.0.1 when no adbHost or remoteAdbHost is configured', function () {
      const driver = createConfiguredDriver();
      driver.caps.adbHost = '';
      driver.opts.remoteAdbHost = '';
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.host, '127.0.0.1');
      assert.strictEqual(driver.espresso.jwproxy.server, '127.0.0.1');
    });
  });
});

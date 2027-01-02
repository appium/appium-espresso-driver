import assert from 'node:assert/strict';
import {Socket} from 'node:net';
import {describe, it, beforeEach, afterEach} from 'node:test';

import {ADB} from 'appium-adb';
import {WebDriverProxy} from 'appium/driver.js';
import sinon from 'sinon';

import {removePortForward, teardown} from '../../../lib/commands/server/index.js';
import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

const UDID = 'emulator-5554';
// a port allocated from SYSTEM_PORT_RANGE; the Espresso server listens on DEVICE_PORT on the device
const SYSTEM_PORT = 8301;
const DEVICE_PORT = 6791;
const APP_PACKAGE = 'io.appium.android.apis';
const QUALIFIED_ACTIVITY = 'io.appium.android.apis.ApiDemos';
// the shape returned by AndroidDriver#getLaunchInfo after parsing the ApiDemos manifest
const LAUNCH_INFO = {
  appPackage: APP_PACKAGE,
  appWaitPackage: APP_PACKAGE,
  appActivity: '.ApiDemos',
  appWaitActivity: '.ApiDemos',
};

describe('server startup commands', function () {
  afterEach(function () {
    sandbox.restore();
  });

  describe('startSession', function () {
    let driver: EspressoDriver;
    let adb: Record<string, any>;
    let espressoStartSession: sinon.SinonStub;
    let stubs: Record<string, sinon.SinonStub>;

    function setUp(opts: Record<string, any>, caps: Record<string, any> = {}, launchInfo?: Record<string, any>) {
      driver = new EspressoDriver({} as any, false);
      adb = {
        curDeviceId: UDID,
        getApiLevel: sandbox.stub().resolves(30),
        setHiddenApiPolicy: sandbox.stub().resolves(),
        toggleGPSLocationProvider: sandbox.stub().resolves(),
        defaultIME: sandbox
          .stub()
          .resolves('com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME'),
        forwardPort: sandbox.stub().resolves(),
        waitForActivity: sandbox.stub().resolves(),
      };
      driver.adb = adb as any;
      const allCaps = {platformName: 'Android', deviceName: 'Android Emulator', ...caps};
      // like in the real driver, opts also contain every capability
      driver.opts = {udid: UDID, systemPort: SYSTEM_PORT, ...allCaps, ...opts} as any;
      driver.caps = allCaps as any;
      espressoStartSession = sandbox.stub().resolves();
      driver.espresso = {startSession: espressoStartSession} as any;
      stubs = {};
      for (const name of [
        'initDevice',
        'setWindowAnimationState',
        'unlock',
        'initAUT',
        'initWebview',
        'addDeviceInfoToCaps',
      ] as const) {
        stubs[name] = sandbox.stub(driver, name as any).resolves();
      }
      // initEspressoServer is synchronous and returns nothing
      stubs.initEspressoServer = sandbox.stub(driver, 'initEspressoServer').returns(undefined);
      stubs.getLaunchInfo = sandbox.stub(driver, 'getLaunchInfo').resolves(launchInfo as any);
      for (const level of ['info', 'warn', 'debug', 'error'] as const) {
        sandbox.stub(driver.log, level);
      }
    }

    it('should start the session with the launch info parsed from the app manifest', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk', appWaitDuration: 30000}, {}, LAUNCH_INFO);
      await driver.startEspressoSession();

      assert.deepStrictEqual(driver.caps, {
        platformName: 'Android',
        deviceName: UDID,
        deviceUDID: UDID,
        appPackage: APP_PACKAGE,
        appWaitPackage: APP_PACKAGE,
        appActivity: QUALIFIED_ACTIVITY,
        appWaitActivity: QUALIFIED_ACTIVITY,
      });
      assert.deepStrictEqual(driver.opts, {
        platformName: 'Android',
        deviceName: 'Android Emulator',
        app: '/tmp/ApiDemos-debug.apk',
        appWaitDuration: 30000,
        udid: UDID,
        systemPort: SYSTEM_PORT,
        ...LAUNCH_INFO,
      });
      assert.strictEqual(driver.jwpProxyActive, true);
      sinon.assert.calledOnceWithExactly(adb.forwardPort, SYSTEM_PORT, DEVICE_PORT);
      sinon.assert.calledOnceWithExactly(espressoStartSession, driver.caps);
      sinon.assert.calledOnceWithExactly(adb.waitForActivity, APP_PACKAGE, QUALIFIED_ACTIVITY, 30000);
      sinon.assert.callOrder(
        stubs.initDevice,
        stubs.setWindowAnimationState,
        adb.forwardPort,
        stubs.initEspressoServer,
        stubs.unlock,
        stubs.initAUT,
        espressoStartSession,
        adb.waitForActivity,
        stubs.addDeviceInfoToCaps,
      );
      sinon.assert.notCalled(stubs.initWebview);
    });

    it('should derive the wait package and activity from opts when getLaunchInfo resolves nothing', async function () {
      // getLaunchInfo resolves nothing when both appPackage and appActivity are provided
      setUp({}, {appPackage: APP_PACKAGE, appActivity: '.view.Controls1'});
      await driver.startEspressoSession();
      assert.strictEqual(driver.caps.appWaitPackage, APP_PACKAGE);
      assert.strictEqual(driver.caps.appActivity, 'io.appium.android.apis.view.Controls1');
      assert.strictEqual(driver.caps.appWaitActivity, 'io.appium.android.apis.view.Controls1');
    });

    it('should relax the hidden api policy on API level 28', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {}, LAUNCH_INFO);
      adb.getApiLevel.resolves(28);
      await driver.startEspressoSession();
      sinon.assert.calledOnceWithExactly(adb.setHiddenApiPolicy, '1', false);
    });

    it('should pass ignoreHiddenApiPolicyError to setHiddenApiPolicy', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk', ignoreHiddenApiPolicyError: true}, {}, LAUNCH_INFO);
      adb.getApiLevel.resolves(33);
      await driver.startEspressoSession();
      sinon.assert.calledOnceWithExactly(adb.setHiddenApiPolicy, '1', true);
    });

    it('should not touch the hidden api policy on API level 27', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {}, LAUNCH_INFO);
      adb.getApiLevel.resolves(27);
      await driver.startEspressoSession();
      sinon.assert.notCalled(adb.setHiddenApiPolicy);
    });

    for (const [gpsEnabled, verb] of [
      [true, 'enable'],
      [false, 'disable'],
    ] as const) {
      it(`should ${verb} the gps location provider when gpsEnabled is ${gpsEnabled}`, async function () {
        setUp({app: '/tmp/ApiDemos-debug.apk', gpsEnabled}, {}, LAUNCH_INFO);
        await driver.startEspressoSession();
        sinon.assert.calledOnceWithExactly(adb.toggleGPSLocationProvider, gpsEnabled);
      });
    }

    it('should not toggle the gps location provider when gpsEnabled is unset', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {}, LAUNCH_INFO);
      await driver.startEspressoSession();
      sinon.assert.notCalled(adb.toggleGPSLocationProvider);
    });

    it('should remember the default IME when hideKeyboard is set', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk', hideKeyboard: true}, {}, LAUNCH_INFO);
      await driver.startEspressoSession();
      assert.strictEqual(
        driver._originalIme,
        'com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME',
      );
    });

    it('should not read the default IME when hideKeyboard is unset', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {}, LAUNCH_INFO);
      await driver.startEspressoSession();
      sinon.assert.notCalled(adb.defaultIME);
      assert.strictEqual(driver._originalIme, null);
    });

    it('should enable window animation when disableWindowAnimation is false', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {disableWindowAnimation: false}, LAUNCH_INFO);
      await driver.startEspressoSession();
      sinon.assert.calledOnceWithExactly(stubs.setWindowAnimationState, true);
    });

    it('should keep window animation disabled when disableWindowAnimation is unset', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {}, LAUNCH_INFO);
      await driver.startEspressoSession();
      sinon.assert.calledOnceWithExactly(stubs.setWindowAnimationState, false);
    });

    it('should throw an error naming udid before forwarding the port when udid is missing', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk', udid: undefined}, {}, LAUNCH_INFO);
      await assert.rejects(driver.startEspressoSession(), /\budid\b/);
      sinon.assert.notCalled(stubs.initEspressoServer);
      sinon.assert.notCalled(adb.forwardPort);
    });

    it('should skip the device unlock when skipUnlock is set', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk', skipUnlock: true}, {}, LAUNCH_INFO);
      await driver.startEspressoSession();
      sinon.assert.notCalled(stubs.unlock);
    });

    it('should throw an error naming appActivity when no launchable activity could be resolved', async function () {
      // what getLaunchInfo returns for a manifest with an empty launchable activity name
      setUp(
        {app: '/tmp/ApiDemos-debug.apk'},
        {},
        {
          appPackage: APP_PACKAGE,
          appWaitPackage: APP_PACKAGE,
          appActivity: undefined,
          appWaitActivity: undefined,
        },
      );
      await assert.rejects(driver.startEspressoSession(), /\bappActivity\b/);
      sinon.assert.notCalled(espressoStartSession);
      assert.strictEqual(driver.jwpProxyActive, false);
    });

    it('should qualify the appWaitActivity capability with appWaitPackage and wait for it', async function () {
      setUp(
        {app: '/tmp/ApiDemos-debug.apk', appWaitDuration: 30000},
        {appWaitPackage: 'com.android.settings', appWaitActivity: '.Settings'},
        {...LAUNCH_INFO, appWaitPackage: 'com.android.settings', appWaitActivity: '.Settings'},
      );
      await driver.startEspressoSession();
      assert.strictEqual(driver.caps.appWaitActivity, 'com.android.settings.Settings');
      assert.strictEqual(driver.caps.appActivity, QUALIFIED_ACTIVITY);
      sinon.assert.calledOnceWithExactly(
        adb.waitForActivity,
        'com.android.settings',
        'com.android.settings.Settings',
        30000,
      );
    });

    it('should not wait for the application activity when autoLaunch is false', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {autoLaunch: false}, LAUNCH_INFO);
      await driver.startEspressoSession();
      sinon.assert.calledOnceWithExactly(espressoStartSession, driver.caps);
      sinon.assert.notCalled(adb.waitForActivity);
      assert.strictEqual(driver.jwpProxyActive, true);
    });

    it('should switch to the webview context after the activity started when autoWebview is set', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk', autoWebview: true}, {}, LAUNCH_INFO);
      await driver.startEspressoSession();
      sinon.assert.callOrder(adb.waitForActivity, stubs.initWebview, stubs.addDeviceInfoToCaps);
    });

    it('should leave proxying inactive when the Espresso server fails to start', async function () {
      setUp({app: '/tmp/ApiDemos-debug.apk'}, {}, LAUNCH_INFO);
      const error = new Error('Timed out waiting for Espresso server to be online');
      espressoStartSession.rejects(error);
      await assert.rejects(driver.startEspressoSession(), (err) => err === error);
      assert.strictEqual(driver.jwpProxyActive, false);
      sinon.assert.notCalled(adb.waitForActivity);
      sinon.assert.notCalled(stubs.addDeviceInfoToCaps);
    });
  });

  describe('system port of parallel sessions', function () {
    const OTHER_UDID = 'emulator-5556';
    let forwards: Map<string, string>;
    let localServices: string[];
    let connect: sinon.SinonStub;
    const drivers: EspressoDriver[] = [];

    beforeEach(function () {
      forwards = new Map();
      localServices = [];
      // The fake forwards do not listen, like those of a remote ADB host or of a session which has just started
      connect = sandbox.stub(Socket.prototype, 'connect').callsFake(function (this: Socket, port: any, host: any) {
        if (localServices.includes(`${host}:${port}`)) {
          this.emit('connect');
        } else {
          this.destroy(Object.assign(new Error(`connect ECONNREFUSED ${port}`), {code: 'ECONNREFUSED'}));
        }
        return this;
      } as any);
    });

    afterEach(async function () {
      for (const driver of drivers.splice(0)) {
        await driver.deleteSession();
      }
    });

    /**
     * Like the real ADB server: a plain forward takes over the port of another device, and its removal does
     * not check the device. Not made of sandbox stubs, so a leftover session can never reach a real adb.
     */
    function createAdb(udid: string): ADB {
      const resolved = async () => {};
      return Object.assign(new ADB({udid} as any), {
        getApiLevel: async () => 27,
        isAppInstalled: async () => true,
        waitForActivity: resolved,
        forceStop: resolved,
        stopLogcat: resolved,
        adbExec: async ([command, ...args]: string[]) => {
          assert.strictEqual(command, 'forward');
          if (args[0] === '--remove') {
            assert.ok(forwards.delete(args[1]), `listener '${args[1]}' not found`);
            return '';
          }
          const [port] = args.slice(-2);
          if (args[0] === '--no-rebind' && forwards.has(port)) {
            throw new Error('adb: error: cannot rebind existing socket');
          }
          forwards.set(port, udid);
          return '';
        },
      }) as ADB;
    }

    function createDriver(udid: string): EspressoDriver {
      const driver = new EspressoDriver({} as any, false);
      drivers.push(driver);
      sandbox.stub(driver, 'getDeviceInfoFromCaps').resolves({udid, emPort: 5554});
      sandbox.stub(driver, 'createADB').resolves(createAdb(udid));
      for (const name of [
        'initDevice',
        'setWindowAnimationState',
        'unlock',
        'initAUT',
        'addDeviceInfoToCaps',
      ] as const) {
        sandbox.stub(driver, name as any).resolves();
      }
      sandbox.stub(driver, 'initEspressoServer').callsFake(() => {
        driver.espresso = {startSession: async () => {}, deleteSession: async () => {}} as any;
      });
      return driver;
    }

    async function createSession(driver: EspressoDriver, caps: Record<string, any> = {}): Promise<void> {
      await driver.createSession({
        firstMatch: [{}],
        alwaysMatch: {
          platformName: 'Android',
          'appium:appPackage': APP_PACKAGE,
          'appium:appActivity': '.ApiDemos',
          ...caps,
        },
      } as any);
    }

    it('should keep a separate forward for each device', async function () {
      const first = createDriver(UDID);
      const second = createDriver(OTHER_UDID);
      await Promise.all([createSession(first), createSession(second)]);
      assert.notStrictEqual(first.opts.systemPort, second.opts.systemPort);
      assert.strictEqual(forwards.get(`tcp:${first.opts.systemPort}`), UDID);
      assert.strictEqual(forwards.get(`tcp:${second.opts.systemPort}`), OTHER_UDID);

      await first.deleteSession();
      assert.deepStrictEqual([...forwards], [[`tcp:${second.opts.systemPort}`, OTHER_UDID]]);
      await second.deleteSession();
      assert.strictEqual(forwards.size, 0);
    });

    it('should not remove the forward of another session when startup fails before the own forward', async function () {
      const first = createDriver(UDID);
      await createSession(first);
      const second = createDriver(OTHER_UDID);
      (second.initDevice as sinon.SinonStub).rejects(new Error('device offline'));
      await assert.rejects(createSession(second, {'appium:systemPort': first.opts.systemPort}), /device offline/);
      assert.deepStrictEqual([...forwards], [[`tcp:${first.opts.systemPort}`, UDID]]);
    });

    it('should skip the ports used by local services', async function () {
      localServices = ['127.0.0.1:8300', '127.0.0.1:8301'];
      const driver = createDriver(UDID);
      await createSession(driver);
      assert.deepStrictEqual([...forwards], [['tcp:8302', UDID]]);
    });

    for (const host of ['localhost', '::1']) {
      it(`should skip the ports used by local services on the ADB host ${host}`, async function () {
        localServices = [`${host}:8300`];
        const driver = createDriver(UDID);
        await createSession(driver, {'appium:adbHost': host});
        assert.deepStrictEqual([...forwards], [['tcp:8301', UDID]]);
      });
    }

    it('should leave the port check to adb if the ADB host is remote', async function () {
      forwards.set('tcp:8300', OTHER_UDID);
      localServices = ['127.0.0.1:8301'];
      const driver = createDriver(UDID);
      await createSession(driver, {'appium:remoteAdbHost': '192.168.1.50'});
      assert.deepStrictEqual(
        [...forwards],
        [
          ['tcp:8300', OTHER_UDID],
          ['tcp:8301', UDID],
        ],
      );
      sinon.assert.notCalled(connect);
    });

    for (const reason of [
      'cannot bind listener: Address already in use',
      'cannot bind listener: cannot bind to 127.0.0.1:8300: (10013)',
      "cannot bind 'tcp:8300'",
    ]) {
      it(`should try the next port if adb reports "${reason}"`, async function () {
        const driver = createDriver(UDID);
        const adb = await driver.createADB();
        sandbox
          .stub(adb, 'adbExec')
          .callThrough()
          .onFirstCall()
          .rejects(new Error(`adb: error: ${reason}`));
        await createSession(driver);
        assert.deepStrictEqual([...forwards], [['tcp:8301', UDID]]);
      });
    }

    it('should fail without touching the existing forwards when the whole range is taken', async function () {
      for (let port = 8300; port <= 8399; port++) {
        forwards.set(`tcp:${port}`, OTHER_UDID);
      }
      await assert.rejects(
        createSession(createDriver(UDID)),
        /8300\.\.8399.+adb forward --list.+adb -s <udid> forward --remove tcp:<port>/,
      );
      assert.strictEqual(forwards.size, 100);
      assert.ok([...forwards.values()].every((udid) => udid === OTHER_UDID));
    });

    it('should not try other ports when adb fails for another reason', async function () {
      const driver = createDriver(UDID);
      const adb = await driver.createADB();
      const adbExec = sandbox.stub(adb, 'adbExec').rejects(new Error(`adb: error: device '${UDID}' not found`));
      await assert.rejects(createSession(driver), /not found/);
      sinon.assert.calledOnce(adbExec);
    });

    it('should forward an explicitly requested port even if it is taken', async function () {
      forwards.set(`tcp:${SYSTEM_PORT}`, OTHER_UDID);
      const driver = createDriver(UDID);
      await createSession(driver, {'appium:systemPort': SYSTEM_PORT});
      assert.deepStrictEqual([...forwards], [[`tcp:${SYSTEM_PORT}`, UDID]]);
      await driver.deleteSession();
      assert.strictEqual(forwards.size, 0);
    });
  });

  describe('initServer', function () {
    function createDriver(opts: Record<string, any>): EspressoDriver {
      const driver = new EspressoDriver({} as any, false);
      driver.adb = new ADB();
      driver.opts = {systemPort: SYSTEM_PORT, tmpDir: '/tmp/appium-espresso', appPackage: APP_PACKAGE, ...opts} as any;
      sandbox.stub(driver.log, 'error');
      return driver;
    }

    it('should map the driver options onto the EspressoRunner', function () {
      const driver = createDriver({
        forceEspressoRebuild: true,
        espressoBuildConfig: '{"additionalAppDependencies":["com.google.android.material:material:1.11.0"]}',
        showGradleLog: true,
        espressoServerLaunchTimeout: 90000,
        androidInstallTimeout: 120000,
        disableSuppressAccessibilityService: true,
        useKeystore: true,
        keystorePath: '/home/user/.android/debug.keystore',
        keystorePassword: 'store-secret',
        keyAlias: 'androiddebugkey',
        keyPassword: 'key-secret',
      });
      driver.basePath = '/wd/hub';
      driver.initEspressoServer();

      const {espresso} = driver;
      assert.strictEqual(espresso.adb, driver.adb);
      assert.strictEqual(espresso.systemPort, SYSTEM_PORT);
      assert.strictEqual(espresso.devicePort, DEVICE_PORT);
      assert.strictEqual(espresso.appPackage, APP_PACKAGE);
      assert.strictEqual(espresso.tmpDir, '/tmp/appium-espresso');
      assert.strictEqual(espresso.forceEspressoRebuild, true);
      assert.strictEqual(
        espresso.espressoBuildConfig,
        '{"additionalAppDependencies":["com.google.android.material:material:1.11.0"]}',
      );
      assert.strictEqual(espresso.showGradleLog, true);
      assert.strictEqual(espresso.serverLaunchTimeout, 90000);
      assert.strictEqual(espresso.androidInstallTimeout, 120000);
      assert.strictEqual(espresso.disableSuppressAccessibilityService, true);
      const {keystoreFile, keystorePassword, keyAlias, keyPassword} = espresso.signingConfig ?? {};
      assert.deepStrictEqual(
        {keystoreFile, keystorePassword, keyAlias, keyPassword},
        {
          keystoreFile: '/home/user/.android/debug.keystore',
          keystorePassword: 'store-secret',
          keyAlias: 'androiddebugkey',
          keyPassword: 'key-secret',
        },
      );
      assert.strictEqual(espresso.jwproxy.reqBasePath, '/wd/hub');
    });

    it('should pass false for forceEspressoRebuild and showGradleLog when they are unset', function () {
      const driver = createDriver({});
      driver.initEspressoServer();
      assert.strictEqual(driver.espresso.forceEspressoRebuild, false);
      assert.strictEqual(driver.espresso.showGradleLog, false);
    });

    it('should route proxyCommand through the jwproxy of the new runner', async function () {
      const command = sandbox.stub(WebDriverProxy.prototype, 'command').resolves({ready: true});
      const driver = createDriver({});
      driver.initEspressoServer();
      assert.ok(driver.proxyCommand);
      assert.deepStrictEqual(await driver.proxyCommand('/status', 'GET'), {ready: true});
      sinon.assert.calledOnceWithExactly(command, '/status', 'GET');
      assert.strictEqual(command.firstCall.thisValue, driver.espresso.jwproxy);
    });

    it('should route proxyReqRes through the jwproxy of the new runner', async function () {
      const proxyReqRes = sandbox.stub(WebDriverProxy.prototype, 'proxyReqRes').resolves();
      const driver = createDriver({});
      driver.initEspressoServer();
      assert.ok(driver.proxyReqRes);
      const req = {} as any;
      const res = {} as any;
      await driver.proxyReqRes(req, res);
      sinon.assert.calledOnceWithExactly(proxyReqRes, req, res);
      assert.strictEqual(proxyReqRes.firstCall.thisValue, driver.espresso.jwproxy);
    });

    for (const option of ['systemPort', 'tmpDir', 'appPackage']) {
      it(`should throw an error naming ${option} when ${option} is missing`, function () {
        const driver = createDriver({[option]: undefined});
        assert.throws(() => driver.initEspressoServer(), new RegExp(`\\b${option}\\b`));
        assert.strictEqual(driver.espresso, undefined);
      });
    }
  });

  describe('teardown', function () {
    let driver: EspressoDriver;
    let deleteSession: sinon.SinonStub;

    beforeEach(function () {
      driver = new EspressoDriver({} as any, false);
      deleteSession = sandbox.stub().resolves();
      driver.espresso = {deleteSession} as any;
    });

    it('should delete the Espresso session and drop the runner when proxying is active', async function () {
      driver.jwpProxyActive = true;
      await teardown(driver);
      sinon.assert.calledOnce(deleteSession);
      assert.strictEqual(driver.espresso, null);
      assert.strictEqual(driver.jwpProxyActive, false);
    });

    it('should stop running instrumentation even when proxying is inactive', async function () {
      driver.jwpProxyActive = false;
      driver.espresso = {deleteSession, instProcess: {isRunning: true}} as any;
      await teardown(driver);
      sinon.assert.calledOnce(deleteSession);
      assert.strictEqual(driver.espresso, null);
    });

    it('should drop the runner without deleting the session when proxying is inactive', async function () {
      driver.jwpProxyActive = false;
      await teardown(driver);
      sinon.assert.notCalled(deleteSession);
      assert.strictEqual(driver.espresso, null);
    });

    it('should reset jwpProxyActive when there is no runner', async function () {
      (driver as any).espresso = null;
      driver.jwpProxyActive = true;
      await teardown(driver);
      assert.strictEqual(driver.jwpProxyActive, false);
    });
  });

  describe('removePortForward', function () {
    let driver: EspressoDriver;
    let adbRemovePortForward: sinon.SinonStub;
    let warn: sinon.SinonStub;

    beforeEach(function () {
      driver = new EspressoDriver({} as any, false);
      adbRemovePortForward = sandbox.stub().resolves();
      driver.adb = {removePortForward: adbRemovePortForward} as any;
      warn = sandbox.stub(driver.log, 'warn');
    });

    it('should remove the forward of the system port', async function () {
      driver.forwardedSystemPort = SYSTEM_PORT;
      await removePortForward(driver);
      await removePortForward(driver);
      sinon.assert.calledOnceWithExactly(adbRemovePortForward, SYSTEM_PORT);
      sinon.assert.notCalled(warn);
    });

    it('should log a warning instead of throwing when adb fails to remove the forward', async function () {
      // the error appium-adb's adbExec throws when the forward does not exist
      const message =
        `Error executing adbExec. Original error: 'Command '/home/user/Android/Sdk/platform-tools/adb -P 5037 -s ${UDID} ` +
        `forward --remove tcp\\:${SYSTEM_PORT}' exited with code 1'; ` +
        `Command output: adb: error: listener 'tcp:${SYSTEM_PORT}' not found\n`;
      driver.forwardedSystemPort = SYSTEM_PORT;
      adbRemovePortForward.rejects(new Error(message));
      await removePortForward(driver);
      sinon.assert.calledOnce(warn);
      assert.ok(warn.firstCall.args[0].includes(message), warn.firstCall.args[0]);
    });

    it('should not call adb when the session has not forwarded the port', async function () {
      driver.opts = {systemPort: SYSTEM_PORT} as any;
      await removePortForward(driver);
      sinon.assert.notCalled(adbRemovePortForward);
    });
  });
});

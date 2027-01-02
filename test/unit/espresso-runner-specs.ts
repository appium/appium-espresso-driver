import assert from 'node:assert/strict';
import {EventEmitter} from 'node:events';
import {promises as nodeFs} from 'node:fs';
import path from 'node:path';
import {describe, it, beforeEach, afterEach} from 'node:test';

import {ADB} from 'appium-adb';
import {fs, logger} from 'appium/support.js';
import axios from 'axios';
import sinon from 'sinon';
import {SubProcess} from 'teen_process';

import {TARGET_PACKAGE_CONTAINER, TEST_APK_PKG} from '../../lib/commands/server/constants.js';
import {EspressoRunner, ServerBuilder} from '../../lib/commands/server/index.js';
import {getPackageInfoSync} from '../../lib/utils/index.js';

const log = logger.getLogger('Espresso');

const REQUIRED_PARAMS = [
  'adb',
  'tmpDir',
  'host',
  'systemPort',
  'devicePort',
  'appPackage',
  'forceEspressoRebuild',
] as const;

const sandbox = sinon.createSandbox();

describe('espresso-runner', function () {
  afterEach(function () {
    sandbox.restore();
  });

  function getOpts(params: string[]) {
    const opts: any = {};
    for (const param of params) {
      opts[param] = 'value';
    }
    return opts;
  }
  describe('constructor', function () {
    function runConstructorTest(opts: any, missingParam: string) {
      it(`should error out if missing '${missingParam}' parameter`, function () {
        assert.throws(
          function () {
            new EspressoRunner(log, opts);
          },
          new Error(`Option '${missingParam}' is required!`),
        );
      });
    }
    for (const requiredParam of REQUIRED_PARAMS) {
      const params = REQUIRED_PARAMS.filter((el) => el !== requiredParam);
      const opts = getOpts(params);
      runConstructorTest(opts, requiredParam);
    }
  });

  describe('buildNewModServer', function () {
    function createRunner() {
      return new EspressoRunner(log, {
        adb: {curDeviceId: 'emulator-5554'} as ADB,
        tmpDir: 'tmp',
        host: 'localhost',
        systemPort: 4724,
        devicePort: 6790,
        appPackage: 'io.appium.example',
        forceEspressoRebuild: true,
      });
    }

    it('should wait for cleanup with bounded retries before copying and building', async function () {
      let finishCleanup!: () => void;
      const cleanup = new Promise<void>((resolve) => {
        finishCleanup = resolve;
      });
      const rmStub = sandbox.stub(nodeFs, 'rm').returns(cleanup);
      const mkdirStub = sandbox.stub(fs, 'mkdirp').resolves();
      const walkStub = sandbox.stub(fs, 'walkDir').resolves();
      const copyStub = sandbox.stub(fs, 'copyFile').resolves();
      const buildStub = sandbox.stub(ServerBuilder.prototype, 'build').resolves();

      const build = createRunner().buildNewModServer();
      sinon.assert.calledOnceWithExactly(rmStub, path.resolve('tmp', 'espresso-server-emulator-5554'), {
        recursive: true,
        force: true,
        maxRetries: 3,
        retryDelay: 100,
      });
      sinon.assert.notCalled(mkdirStub);
      sinon.assert.notCalled(walkStub);
      sinon.assert.notCalled(buildStub);

      finishCleanup();
      await build;
      sinon.assert.calledOnce(buildStub);
      sinon.assert.calledOnce(copyStub);
      sinon.assert.callOrder(rmStub, mkdirStub, walkStub, buildStub, copyStub);
    });

    for (const code of ['EBUSY', 'EACCES']) {
      it(`should stop before copying or building when cleanup rejects with ${code}`, async function () {
        const error = Object.assign(new Error('Cannot remove build folder'), {code});
        sandbox.stub(nodeFs, 'rm').rejects(error);
        const mkdirStub = sandbox.stub(fs, 'mkdirp').resolves();
        const walkStub = sandbox.stub(fs, 'walkDir').resolves();
        const copyStub = sandbox.stub(fs, 'copyFile').resolves();
        const buildStub = sandbox.stub(ServerBuilder.prototype, 'build').resolves();

        await assert.rejects(createRunner().buildNewModServer(), (err) => err === error);
        sinon.assert.notCalled(mkdirStub);
        sinon.assert.notCalled(walkStub);
        sinon.assert.notCalled(copyStub);
        sinon.assert.notCalled(buildStub);
      });
    }
  });

  describe('installServer', function () {
    const adbCmd = new ADB();
    let uninstallCount = -1;
    let installCount = -1;
    const commonStub = {
      APP_INSTALL_STATE: {
        NEWER_VERSION_INSTALLED: adbCmd.APP_INSTALL_STATE.NEWER_VERSION_INSTALLED,
        OLDER_VERSION_INSTALLED: adbCmd.APP_INSTALL_STATE.OLDER_VERSION_INSTALLED,
        NOT_INSTALLED: adbCmd.APP_INSTALL_STATE.NOT_INSTALLED,
      },
      uninstallApk: () => {
        uninstallCount += 1;
        return uninstallCount;
      },
      install: () => {
        installCount += 1;
        return installCount;
      },
    };

    it('should install newer server', async function () {
      sandbox.stub(ADB, 'createADB').callsFake(function () {
        uninstallCount = -1;
        installCount = -1;
        return Promise.resolve(
          Object.assign(commonStub, {
            getApplicationInstallState: () => adbCmd.APP_INSTALL_STATE.NEWER_VERSION_INSTALLED,
          }) as any,
        );
      });

      const adb = await ADB.createADB();
      const espresso = new EspressoRunner(log, {
        adb,
        tmpDir: 'tmp',
        host: 'localhost',
        systemPort: 4724,
        devicePort: 6790,
        appPackage: 'io.appium.example',
        forceEspressoRebuild: false,
      });

      await espresso.installServer();
      assert.strictEqual((espresso.adb as any).uninstallApk(), 1);
      assert.strictEqual((espresso.adb as any).install(), 1);
    });

    it('should install older server', async function () {
      sandbox.stub(ADB, 'createADB').callsFake(function () {
        uninstallCount = -1;
        installCount = -1;
        return Promise.resolve(
          Object.assign(commonStub, {
            getApplicationInstallState: () => adbCmd.APP_INSTALL_STATE.OLDER_VERSION_INSTALLED,
          }) as any,
        );
      });

      const adb = await ADB.createADB();
      const espresso = new EspressoRunner(log, {
        adb,
        tmpDir: 'tmp',
        host: 'localhost',
        systemPort: 4724,
        devicePort: 6790,
        appPackage: 'io.appium.example',
        forceEspressoRebuild: false,
      });

      await espresso.installServer();
      assert.strictEqual((espresso.adb as any).uninstallApk(), 1);
      assert.strictEqual((espresso.adb as any).install(), 1);
    });

    it('should install from no server', async function () {
      sandbox.stub(ADB, 'createADB').callsFake(function () {
        uninstallCount = -1;
        installCount = -1;
        return Promise.resolve(
          Object.assign(commonStub, {
            getApplicationInstallState: () => adbCmd.APP_INSTALL_STATE.NOT_INSTALLED,
          }) as any,
        );
      });

      const adb = await ADB.createADB();
      const espresso = new EspressoRunner(log, {
        adb,
        tmpDir: 'tmp',
        host: 'localhost',
        systemPort: 4724,
        devicePort: 6790,
        appPackage: 'io.appium.example',
        forceEspressoRebuild: false,
      });

      await espresso.installServer();
      assert.strictEqual(espresso.adb.uninstallApk('io.appium.espressoserver.test'), 0);
      assert.strictEqual(espresso.adb.install('path/to/apk'), 1);
    });

    it('should raise an error when it fails to install an apk', async function () {
      sandbox.stub(ADB, 'createADB').callsFake(function () {
        uninstallCount = -1;
        installCount = -1;
        return Promise.resolve(
          Object.assign(commonStub, {
            getApplicationInstallState: () => adbCmd.APP_INSTALL_STATE.NOT_INSTALLED,
            install: () => {
              throw new Error('error happened');
            },
          }) as any,
        );
      });

      const adb = await ADB.createADB();
      const espresso = new EspressoRunner(log, {
        adb,
        tmpDir: 'tmp',
        host: 'localhost',
        systemPort: 4724,
        devicePort: 6790,
        appPackage: 'io.appium.example',
        forceEspressoRebuild: false,
      });

      await assert.rejects(espresso.installServer(), /error happened/i);
      assert.strictEqual((espresso.adb as any).uninstallApk(), 0);
    });
  });

  function createTestRunner(adb: Record<string, unknown>, forceEspressoRebuild = false, serverLaunchTimeout?: number) {
    return new EspressoRunner(log, {
      adb: {curDeviceId: 'emulator-5554', ...adb} as unknown as ADB,
      tmpDir: 'tmp',
      host: 'localhost',
      systemPort: 4724,
      devicePort: 6790,
      appPackage: 'io.appium.example',
      forceEspressoRebuild,
      serverLaunchTimeout,
    });
  }

  describe('cleanupSessionLeftovers', function () {
    it('should list and delete the leftover sessions if the host is an IPv6 address', async function () {
      const clock = sandbox.useFakeTimers({toFake: ['setTimeout', 'clearTimeout']});
      const requests: string[] = [];
      sandbox.stub(axios.defaults, 'adapter').value(async (config: any) => {
        requests.push(`${config.method.toUpperCase()} ${new URL(config.url).href}`);
        return {data: {value: [{id: 'leftover'}]}, status: 200, statusText: 'OK', headers: {}, config};
      });
      const runner = new EspressoRunner(log, {
        adb: {curDeviceId: 'emulator-5554'} as ADB,
        tmpDir: 'tmp',
        host: '::1',
        systemPort: 8300,
        devicePort: 6791,
        appPackage: 'io.appium.example',
        forceEspressoRebuild: false,
      });

      const cleanup = (runner as unknown as {cleanupSessionLeftovers: () => Promise<void>}).cleanupSessionLeftovers();
      await clock.runAllAsync();
      await cleanup;
      assert.deepStrictEqual(requests, ['GET http://[::1]:8300/sessions', 'DELETE http://[::1]:8300/session/leftover']);
    });
  });

  describe('isAppPackageChanged', function () {
    it('should return true without reading the record when no package was recorded', async function () {
      const fileExists = sandbox.stub().resolves(false);
      const shell = sandbox.stub().resolves('io.appium.example\n');

      assert.equal(await createTestRunner({fileExists, shell}).isAppPackageChanged(), true);
      sinon.assert.calledOnceWithExactly(fileExists, TARGET_PACKAGE_CONTAINER);
      sinon.assert.notCalled(shell);
    });

    it('should return false when the recorded package matches appPackage', async function () {
      const fileExists = sandbox.stub().resolves(true);
      const shell = sandbox.stub().resolves('io.appium.example\n');

      assert.equal(await createTestRunner({fileExists, shell}).isAppPackageChanged(), false);
      sinon.assert.calledOnceWithExactly(shell, ['cat', TARGET_PACKAGE_CONTAINER]);
    });

    it('should return true when the recorded package differs from appPackage', async function () {
      const fileExists = sandbox.stub().resolves(true);
      const shell = sandbox.stub().resolves('io.appium.other\n');

      assert.equal(await createTestRunner({fileExists, shell}).isAppPackageChanged(), true);
    });
  });

  describe('installTestApk', function () {
    interface DeviceState {
      forceEspressoRebuild: boolean;
      recordedPackage?: string;
      apkCached: boolean;
      signed: boolean;
    }

    function createRunner(state: DeviceState) {
      let apkExists = state.apkCached;
      const adb = {
        fileExists: sandbox.stub().resolves(state.recordedPackage !== undefined),
        shell: sandbox.stub().resolves(state.recordedPackage === undefined ? '' : `${state.recordedPackage}\n`),
        checkApkCert: sandbox.stub().resolves(state.signed),
        sign: sandbox.stub().resolves(),
        uninstallApk: sandbox.stub().resolves(true),
      };
      const runner = createTestRunner(adb, state.forceEspressoRebuild);
      sandbox.stub(fs, 'exists').callsFake(async (p) => p === runner.modServerPath && apkExists);
      const unlink = sandbox.stub(fs, 'unlink').callsFake(async () => {
        apkExists = false;
      });
      const build = sandbox.stub(runner, 'buildNewModServer').callsFake(async () => {
        apkExists = true;
      });
      const installServer = sandbox.stub(runner, 'installServer').resolves();
      return {runner, adb, unlink, build, installServer};
    }

    it('should delete, rebuild and reinstall the server when forceEspressoRebuild is set', async function () {
      const {runner, adb, unlink, build, installServer} = createRunner({
        forceEspressoRebuild: true,
        recordedPackage: 'io.appium.example',
        apkCached: true,
        signed: true,
      });

      await runner.installTestApk();
      sinon.assert.notCalled(adb.fileExists);
      sinon.assert.calledOnceWithExactly(unlink, runner.modServerPath);
      sinon.assert.calledOnce(build);
      sinon.assert.calledOnceWithExactly(adb.uninstallApk, TEST_APK_PKG);
      sinon.assert.callOrder(unlink, build, adb.checkApkCert, adb.uninstallApk, installServer);
    });

    it('should reuse the cached signed server when the app package is unchanged', async function () {
      const {runner, adb, unlink, build, installServer} = createRunner({
        forceEspressoRebuild: false,
        recordedPackage: 'io.appium.example',
        apkCached: true,
        signed: true,
      });

      await runner.installTestApk();
      sinon.assert.notCalled(unlink);
      sinon.assert.notCalled(build);
      sinon.assert.calledOnceWithExactly(adb.checkApkCert, runner.modServerPath);
      sinon.assert.notCalled(adb.sign);
      sinon.assert.notCalled(adb.uninstallApk);
      sinon.assert.calledOnce(installServer);
    });

    it('should delete, rebuild and reinstall the server when the app package has changed', async function () {
      const {runner, adb, unlink, build, installServer} = createRunner({
        forceEspressoRebuild: false,
        recordedPackage: 'io.appium.other',
        apkCached: true,
        signed: true,
      });

      await runner.installTestApk();
      sinon.assert.calledOnceWithExactly(unlink, runner.modServerPath);
      sinon.assert.calledOnce(build);
      sinon.assert.calledOnceWithExactly(adb.uninstallApk, TEST_APK_PKG);
      sinon.assert.calledOnce(installServer);
    });

    it('should delete, rebuild and reinstall the server when no app package was recorded on the device', async function () {
      const {runner, adb, unlink, build, installServer} = createRunner({
        forceEspressoRebuild: false,
        apkCached: true,
        signed: true,
      });

      await runner.installTestApk();
      sinon.assert.calledOnceWithExactly(unlink, runner.modServerPath);
      sinon.assert.calledOnce(build);
      sinon.assert.calledOnceWithExactly(adb.uninstallApk, TEST_APK_PKG);
      sinon.assert.calledOnce(installServer);
    });

    it('should build the server without deleting or uninstalling anything when the cached apk is missing', async function () {
      const {runner, adb, unlink, build, installServer} = createRunner({
        forceEspressoRebuild: false,
        recordedPackage: 'io.appium.example',
        apkCached: false,
        signed: true,
      });

      await runner.installTestApk();
      sinon.assert.notCalled(unlink);
      sinon.assert.calledOnce(build);
      sinon.assert.notCalled(adb.uninstallApk);
      sinon.assert.calledOnce(installServer);
    });

    it('should sign the unsigned cached server and uninstall the old one from the device', async function () {
      const {runner, adb, unlink, build, installServer} = createRunner({
        forceEspressoRebuild: false,
        recordedPackage: 'io.appium.example',
        apkCached: true,
        signed: false,
      });

      await runner.installTestApk();
      sinon.assert.notCalled(unlink);
      sinon.assert.notCalled(build);
      sinon.assert.calledOnceWithExactly(adb.sign, runner.modServerPath);
      sinon.assert.calledOnceWithExactly(adb.uninstallApk, TEST_APK_PKG);
      sinon.assert.callOrder(adb.sign, adb.uninstallApk, installServer);
    });
  });

  describe('startSession', function () {
    // A fixed driver version that differs from package.json, so the version checks
    // do not depend on the current release number (e.g. a minor of 0)
    const DRIVER_VERSION = '7.3.2';
    const CAPS = {platformName: 'Android', 'appium:automationName': 'Espresso'};

    beforeEach(function () {
      // The runner reads the driver version from the cached package info
      sandbox.stub(getPackageInfoSync().manifestPayload, 'version').value(DRIVER_VERSION);
    });

    function status(version: string, packageName = 'io.appium.example'): unknown {
      return {
        ready: true,
        message: 'The server is ready to accept new connections',
        build: {version, packageName},
      };
    }

    function createRunner(serverStatus: unknown) {
      const instProcess = Object.assign(new EventEmitter(), {start: sandbox.stub().resolves(), isRunning: true});
      const adb = {
        shell: sandbox.stub().resolves(''),
        adbExec: sandbox.stub().resolves(''),
        createSubProcess: sandbox.stub().returns(instProcess),
        getReqPermissions: sandbox.stub().resolves([]),
      };
      // A short launch timeout makes a status check regression fail fast instead of waiting 45s
      const runner = createTestRunner(adb, false, 1000);
      const cleanup = runner as unknown as {cleanupSessionLeftovers: () => Promise<void>};
      sandbox.stub(cleanup, 'cleanupSessionLeftovers').resolves();
      const command = sandbox
        .stub(runner.jwproxy, 'command')
        .callsFake(async (url: string) => (url === '/status' ? serverStatus : {}));
      return {runner, adb, command, instProcess};
    }

    it('should keep crash buffer details out of the instrumentation excerpt', async function () {
      const {runner, adb, instProcess} = createRunner(null);
      adb.shell.resolves('01-01 00:00:00.000');
      adb.adbExec.resolves('private crash details: ViewTreeLifecycleOwner not found');
      instProcess.start.callsFake(async () => {
        instProcess.emit('line-stdout', 'old output' + 'x'.repeat(1010));
        instProcess.emit('line-stderr', 'Process crashed');
        instProcess.emit('exit', 1, null);
      });
      await assert.rejects(runner.startSession(CAPS), (err: Error) => {
        assert.match(err.message, /Hint: .*startup-initializer/);
        assert.doesNotMatch(err.message, /private crash details|old output/);
        assert.match(err.message, /Instrumentation output:\n…\nProcess crashed$/);
        return true;
      });
    });

    it('should preserve an unterminated line across interleaved streams', async function () {
      const {runner, adb, command} = createRunner(null);
      const proc = new SubProcess(process.execPath, [
        '-e',
        "process.stdout.write('Process cra'); process.stderr.write('other\\n'); setTimeout(() => process.stdout.write('shed'), 10)",
      ]);
      adb.createSubProcess.returns(proc);
      command.rejects(new Error('down'));
      await assert.rejects(runner.startSession(CAPS), (err: Error) => {
        assert.match(err.message, /Process crashed/);
        assert.match(err.message, /other/);
        return true;
      });
      assert.equal(runner.jwproxy.instrumentationState.crashed, true);
    });

    it('should preserve exception headers, causes and the end of a repeated JUnit trace', async function () {
      const {runner, instProcess} = createRunner(null);
      const header = 'INSTRUMENTATION_STATUS: stack=java.lang.NoSuchMethodError: missing method';
      const cause = 'Caused by: java.lang.IllegalStateException: bad state';
      const frames = Array.from({length: 30}, (_, i) => '    at org.example.Test.invoke(Test.java:' + i + ')');
      const trace = [header, ...frames, cause, ...frames];
      instProcess.start.callsFake(async () => {
        for (const line of [...trace, ...trace, 'FAILURES!!!']) {
          instProcess.emit('line-stdout', line);
        }
        instProcess.emit('exit', 1, null);
      });
      await assert.rejects(runner.startSession(CAPS), (err: Error) => {
        const output = err.message.split('Instrumentation output:\n')[1];
        assert.ok(output.startsWith([header, cause, '…'].join('\n')));
        assert.ok(output.endsWith('FAILURES!!!'));
        assert.ok(output.length <= 1024);
        assert.equal(output.split(cause).length, 2);
        return true;
      });
    });

    it('should mark an oversized dump after a complete diagnostic', async function () {
      const {runner, instProcess} = createRunner(null);
      instProcess.start.callsFake(async () => {
        instProcess.emit('line-stdout', 'Process crashed');
        instProcess.emit('line-stdout', 'x'.repeat(5000));
        instProcess.emit('exit', 1, null);
      });
      await assert.rejects(runner.startSession(CAPS), /Instrumentation output:\nProcess crashed\n…$/);
    });

    it('should preserve full lines up to the output limit', async function () {
      const {runner, instProcess} = createRunner(null);
      instProcess.start.callsFake(async () => {
        instProcess.emit('line-stdout', 'x'.repeat(1020));
        instProcess.emit('line-stdout', 'end');
        instProcess.emit('exit', 1, null);
      });
      await assert.rejects(runner.startSession(CAPS), /Instrumentation output:\nx{1020}\nend$/);
    });

    it('should shorten a single oversized line without splitting a surrogate pair', async function () {
      const {runner, instProcess} = createRunner(null);
      instProcess.start.callsFake(async () => {
        instProcess.emit('line-stderr', 'x'.repeat(1022) + '😀end');
        instProcess.emit('exit', 1, null);
      });
      await assert.rejects(runner.startSession(CAPS), /Instrumentation output:\nx{1022}…$/);
    });

    it('should include the runner output with the socket error advice', async function () {
      const {runner, instProcess} = createRunner(null);
      instProcess.start.callsFake(async () => {
        instProcess.emit('line-stderr', 'java.net.SocketException: denied');
      });
      await assert.rejects(
        runner.startSession(CAPS),
        /INTERNET.*\nInstrumentation output:\njava.net.SocketException: denied/,
      );
    });

    it('should keep the original error when the runner exits silently', async function () {
      const {runner, instProcess} = createRunner(null);
      instProcess.start.callsFake(async () => instProcess.emit('exit', 1, null));
      await assert.rejects(runner.startSession(CAPS), /unexpectedly terminated.*more details$/);
    });

    it('should retain timeout advice when a socket error arrives during the last status request', async function () {
      const {runner, instProcess, command} = createRunner(null);
      let now = 0;
      sandbox.stub(performance, 'now').callsFake(() => now);
      command.callsFake(async () => {
        instProcess.emit('line-stderr', 'java.net.SocketException: denied');
        now += 2000;
        throw new Error('down');
      });
      await assert.rejects(
        runner.startSession(CAPS),
        /Timed out.*espressoServerLaunchTimeout.*\nInstrumentation output:\njava.net.SocketException: denied$/,
      );
    });

    it('should create the session and record appPackage when the server has the driver version', async function () {
      const warn = sandbox.stub(log, 'warn');
      const {runner, adb, command} = createRunner(status(DRIVER_VERSION));

      await runner.startSession(CAPS);
      sinon.assert.notCalled(warn);
      sinon.assert.notCalled(adb.getReqPermissions);
      sinon.assert.calledWithExactly(command, '/session', 'POST', {
        capabilities: {firstMatch: [CAPS], alwaysMatch: {}},
      });
      sinon.assert.calledWithExactly(adb.shell, [
        'sh',
        '-c',
        'echo "$1" > "$2"',
        'sh',
        'io.appium.example',
        TARGET_PACKAGE_CONTAINER,
      ]);
    });

    it('should poll the status again after a failed status request and create the session', async function () {
      // Only the poll interval sleep is faked, so the retry does not wait for real
      const clock = sandbox.useFakeTimers({toFake: ['setTimeout', 'clearTimeout']});
      const {runner, adb, command} = createRunner(status(DRIVER_VERSION));
      // The proxy rejects while the server is not listening yet
      command
        .onFirstCall()
        .rejects(
          new Error(
            'Could not proxy command to the remote server. Original error: connect ECONNREFUSED 127.0.0.1:4724',
          ),
        );

      const session = runner.startSession(CAPS);
      await clock.runAllAsync();
      await session;

      assert.deepEqual(
        command.getCalls().map((call) => call.args[0]),
        ['/status', '/status', '/session'],
      );
      sinon.assert.calledWith(command, '/session', 'POST');
      sinon.assert.calledWithExactly(adb.shell, [
        'sh',
        '-c',
        'echo "$1" > "$2"',
        'sh',
        'io.appium.example',
        TARGET_PACKAGE_CONTAINER,
      ]);
    });

    it('should create the session and record appPackage when the server reports no packageName', async function () {
      const info = sandbox.stub(log, 'info');
      const warn = sandbox.stub(log, 'warn');
      const {runner, adb, command} = createRunner({
        ready: true,
        message: 'The server is ready to accept new connections',
        build: {version: DRIVER_VERSION},
      });

      await runner.startSession(CAPS);
      sinon.assert.calledWithExactly(info, `Connected to Espresso server ${DRIVER_VERSION}`);
      sinon.assert.notCalled(warn);
      sinon.assert.calledWith(command, '/session', 'POST');
      sinon.assert.calledWithExactly(adb.shell, [
        'sh',
        '-c',
        'echo "$1" > "$2"',
        'sh',
        'io.appium.example',
        TARGET_PACKAGE_CONTAINER,
      ]);
    });

    it('should accept a server with a newer minor version without warnings', async function () {
      const info = sandbox.stub(log, 'info');
      const warn = sandbox.stub(log, 'warn');
      const {runner, command} = createRunner(status('7.4.0'));

      await runner.startSession(CAPS);
      sinon.assert.calledWithExactly(info, 'Connected to Espresso server 7.4.0 for io.appium.example');
      sinon.assert.notCalled(warn);
      sinon.assert.calledWith(command, '/session', 'POST');
    });

    it('should accept a server with an older minor version and warn with both versions', async function () {
      const olderVersion = '7.2.2';
      const warn = sandbox.stub(log, 'warn');
      const {runner, command} = createRunner(status(olderVersion));

      await runner.startSession(CAPS);
      sinon.assert.calledOnce(warn);
      const message: string = warn.firstCall.args[0];
      assert.ok(message.includes(olderVersion));
      assert.ok(message.includes(DRIVER_VERSION));
      sinon.assert.calledWith(command, '/session', 'POST');
    });

    it('should reject a server with a different major version without creating a session', async function () {
      const otherVersion = '6.3.2';
      const {runner, adb, command} = createRunner(status(otherVersion));

      await assert.rejects(runner.startSession(CAPS), (err: Error) => {
        assert.ok(err.message.includes(otherVersion));
        assert.ok(err.message.includes(DRIVER_VERSION));
        return true;
      });
      sinon.assert.neverCalledWith(command, '/session', 'POST');
      sinon.assert.neverCalledWithMatch(adb.shell, [sinon.match(TARGET_PACKAGE_CONTAINER)]);
    });

    it('should reject a server built for another application package without creating a session', async function () {
      const {runner, adb, command} = createRunner(status(DRIVER_VERSION, 'io.appium.other'));

      await assert.rejects(runner.startSession(CAPS), (err: Error) => {
        assert.ok(err.message.includes('io.appium.other'));
        assert.ok(err.message.includes('io.appium.example'));
        return true;
      });
      sinon.assert.neverCalledWith(command, '/session', 'POST');
      sinon.assert.neverCalledWithMatch(adb.shell, [sinon.match(TARGET_PACKAGE_CONTAINER)]);
    });

    for (const permission of ['requested', 'missing', 'unavailable']) {
      it(`should tailor socket error advice when INTERNET is ${permission}`, async function () {
        const {runner, adb} = createRunner(null);
        const proc = new EventEmitter();
        adb.createSubProcess.returns(
          Object.assign(proc, {
            start: async () => {
              const line = 'java.net.SocketException: denied';
              proc.emit('output', '', line);
              proc.emit('line-stderr', line);
            },
          }),
        );
        if (permission === 'requested') {
          adb.getReqPermissions.resolves(['android.permission.INTERNET']);
        } else if (permission === 'unavailable') {
          adb.getReqPermissions.rejects(new Error('dumpsys failed'));
        }
        await assert.rejects(runner.startSession(CAPS), (err: Error) => {
          assert.match(err.message, /^Could not connect to the Espresso server/);
          assert.equal(err.message.includes('android.permission.INTERNET'), permission !== 'requested');
          return true;
        });
        sinon.assert.calledOnceWithExactly(adb.getReqPermissions, 'io.appium.example');
      });
    }

    it('should reject a server built before the status reported build info', async function () {
      const {runner, command} = createRunner({ready: true, message: 'The server is ready to accept new connections'});

      await assert.rejects(runner.startSession(CAPS), (err: Error) => {
        assert.ok(err.message.includes(DRIVER_VERSION));
        return true;
      });
      sinon.assert.neverCalledWith(command, '/session', 'POST');
    });
  });
});

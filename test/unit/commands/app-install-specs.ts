import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {describe, it, beforeEach, afterEach} from 'node:test';

import {ADB} from 'appium-adb';
import sinon from 'sinon';

import {initAUT, onPostConfigureApp} from '../../../lib/commands/app-install.js';
import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('app-install', function () {
  let driver: EspressoDriver;
  let tmpDir: string;

  beforeEach(async function () {
    driver = new EspressoDriver({} as any, false);
    driver.adb = new ADB();
    driver.opts = {} as any;
    driver.caps = {} as any;
    tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), 'espresso-other-apps-'));
  });

  afterEach(async function () {
    sandbox.restore();
    await fs.rm(tmpDir, {recursive: true, force: true});
  });

  describe('onPostConfigureApp', function () {
    it('should convert .aab to a universal .apk and sign it', async function () {
      const aabPath = path.join(tmpDir, 'app.aab');
      await fs.writeFile(aabPath, 'aab-bytes');
      const apkPath = path.join(tmpDir, 'app.apk');
      const extractStub = sandbox.stub(driver.adb, 'extractUniversalApk').resolves(apkPath);
      sandbox.stub(driver.adb, 'checkApkCert').resolves(false);
      const signStub = sandbox.stub(driver.adb, 'sign').resolves();

      const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: false} as any);

      assert.deepEqual(result, {appPath: apkPath});
      assert.strictEqual(extractStub.calledOnceWithExactly(aabPath), true);
      assert.strictEqual(signStub.calledOnceWithExactly(apkPath), true);
    });
  });

  describe('initAUT otherApps', function () {
    it('should configure and route both .apk and .apks packages through adb.installOrUpgrade', async function () {
      const apkPath = path.join(tmpDir, 'helper.apk');
      const apksPath = path.join(tmpDir, 'extra.apks');
      await fs.writeFile(apkPath, 'apk-bytes');
      await fs.writeFile(apksPath, 'apks-bytes');

      driver.opts = {
        appPackage: 'io.appium.test',
        otherApps: JSON.stringify([apkPath, apksPath]),
        autoGrantPermissions: true,
        androidInstallTimeout: 45000,
        allowTestPackages: true,
        skipUninstall: true,
        skipServerInstallation: true,
      } as any;

      const installOrUpgradeStub = sandbox.stub(driver.adb, 'installOrUpgrade').resolves();
      sandbox.stub(driver.adb, 'addToDeviceIdleWhitelist').resolves();

      await initAUT.call(driver);

      const expectedOpts = {
        grantPermissions: true,
        timeout: 45000,
        allowTestPackages: true,
      };
      assert.strictEqual(installOrUpgradeStub.callCount, 2);
      assert.strictEqual(installOrUpgradeStub.calledWithExactly(apkPath, undefined, expectedOpts), true);
      assert.strictEqual(installOrUpgradeStub.calledWithExactly(apksPath, undefined, expectedOpts), true);
    });

    it('should accept a single .apks path string in otherApps', async function () {
      const apksPath = path.join(tmpDir, 'bundle.apks');
      await fs.writeFile(apksPath, 'apks-bytes');

      driver.opts = {
        appPackage: 'io.appium.test',
        otherApps: apksPath,
        skipUninstall: true,
        skipServerInstallation: true,
      } as any;

      const installOrUpgradeStub = sandbox.stub(driver.adb, 'installOrUpgrade').resolves();
      sandbox.stub(driver.adb, 'addToDeviceIdleWhitelist').resolves();

      await initAUT.call(driver);

      assert.strictEqual(installOrUpgradeStub.calledOnce, true);
      assert.strictEqual(installOrUpgradeStub.firstCall.args[0], apksPath);
    });

    it('should reject unsupported extensions in otherApps without installing', async function () {
      const aabPath = path.join(tmpDir, 'extra.aab');
      await fs.writeFile(aabPath, 'aab-bytes');

      driver.opts = {
        appPackage: 'io.appium.test',
        otherApps: aabPath,
        skipUninstall: true,
        skipServerInstallation: true,
      } as any;

      const installOrUpgradeStub = sandbox.stub(driver.adb, 'installOrUpgrade').resolves();

      await assert.rejects(initAUT.call(driver), /did not have extensions?: \.apk,\.apks/);
      assert.strictEqual(installOrUpgradeStub.called, false);
    });

    it('should cap otherApps configureApp concurrency at 3 and preserve order', async function () {
      const appPaths = Array.from({length: 5}, (_, idx) => path.join(tmpDir, `bundle-${idx}.apks`));

      driver.opts = {
        appPackage: 'io.appium.test',
        otherApps: JSON.stringify(appPaths),
        skipUninstall: true,
        skipServerInstallation: true,
      } as any;

      let inFlight = 0;
      let maxInFlight = 0;
      const pending: Array<{app: string; resolve: (value: string) => void}> = [];

      const configureAppStub = sandbox.stub().callsFake((app: string) => {
        inFlight += 1;
        maxInFlight = Math.max(maxInFlight, inFlight);
        return new Promise<string>((resolve) => {
          pending.push({
            app,
            resolve: (value: string) => {
              inFlight -= 1;
              resolve(value);
            },
          });
        });
      });
      sandbox.stub(driver, 'helpers').value({...driver.helpers, configureApp: configureAppStub});
      const installOtherApksStub = sandbox.stub(driver, 'installOtherApks').resolves();
      sandbox.stub(driver.adb, 'addToDeviceIdleWhitelist').resolves();

      const flush = () => new Promise<void>((resolve) => setImmediate(resolve));

      const initPromise = initAUT.call(driver);
      await flush();

      assert.strictEqual(pending.length, 3);
      assert.strictEqual(maxInFlight, 3);

      // Resolve out of order to verify asyncmap preserves input ordering.
      const second = pending.splice(1, 1)[0];
      second.resolve(second.app);
      await flush();

      assert.strictEqual(pending.length, 3);
      assert.strictEqual(maxInFlight, 3);

      while (pending.length > 0) {
        const next = pending.shift()!;
        next.resolve(next.app);
        await flush();
      }

      await initPromise;

      assert.strictEqual(maxInFlight, 3);
      assert.strictEqual(configureAppStub.callCount, 5);
      for (const appPath of appPaths) {
        assert.strictEqual(configureAppStub.calledWithExactly(appPath, ['.apk', '.apks']), true);
      }
      assert.strictEqual(installOtherApksStub.calledOnceWithExactly(appPaths), true);
    });
  });
});

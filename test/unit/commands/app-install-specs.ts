import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {describe, it, beforeEach, afterEach} from 'node:test';

import {ADB} from 'appium-adb';
import sinon from 'sinon';

import {initAUT} from '../../../lib/commands/app-install.js';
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
  });
});

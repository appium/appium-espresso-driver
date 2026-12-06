import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import {ADB} from 'appium-adb';
import sinon from 'sinon';

import {
  APK_EXT,
  AAB_EXT,
  APKS_EXT,
  SUPPORTED_EXTENSIONS,
  onPostConfigureApp,
  initAUT,
} from '../../../lib/commands/app-install.js';
import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('app-install', function () {
  let driver: EspressoDriver;

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    driver.adb = new ADB();
    driver.opts = {} as any;
    driver.caps = {} as any;
  });

  afterEach(function () {
    sandbox.restore();
  });

  describe('SUPPORTED_EXTENSIONS', function () {
    it('should include .apk, .aab, and .apks', function () {
      assert.deepStrictEqual(SUPPORTED_EXTENSIONS, [APK_EXT, AAB_EXT, APKS_EXT]);
    });
  });

  describe('onPostConfigureApp', function () {
    it('should presign a local .apks without unzipping or calling extractUniversalApk', async function () {
      const checkCertStub = sandbox.stub(driver.adb, 'checkApkCert').resolves(true);
      const signStub = sandbox.stub(driver.adb, 'sign');
      const extractStub = sandbox.stub(driver.adb, 'extractUniversalApk');
      const unzipStub = sandbox.stub(driver, 'unzipApp');

      const result = await onPostConfigureApp.call(driver, {
        appPath: '/tmp/app.apks',
        isUrl: false,
        originalAppLink: '/tmp/app.apks',
      });

      assert.strictEqual(result, undefined);
      assert.strictEqual(checkCertStub.calledOnceWithExactly('/tmp/app.apks'), true);
      assert.strictEqual(signStub.called, false);
      assert.strictEqual(extractStub.called, false);
      assert.strictEqual(unzipStub.called, false);
    });

    it('should cache a remote .apks without unzipping or calling extractUniversalApk', async function () {
      const checkCertStub = sandbox.stub(driver.adb, 'checkApkCert').resolves(true);
      const extractStub = sandbox.stub(driver.adb, 'extractUniversalApk');
      const unzipStub = sandbox.stub(driver, 'unzipApp');

      const result = await onPostConfigureApp.call(driver, {
        appPath: '/tmp/downloaded.apks',
        isUrl: true,
        originalAppLink: 'https://example.com/app.apks',
      });

      assert.deepStrictEqual(result, {appPath: '/tmp/downloaded.apks'});
      assert.strictEqual(checkCertStub.calledOnceWithExactly('/tmp/downloaded.apks'), true);
      assert.strictEqual(extractStub.called, false);
      assert.strictEqual(unzipStub.called, false);
    });

    it('should handle a .zip archive containing a .apks without calling extractUniversalApk', async function () {
      const checkCertStub = sandbox.stub(driver.adb, 'checkApkCert').resolves(true);
      const extractStub = sandbox.stub(driver.adb, 'extractUniversalApk');
      const unzipStub = sandbox.stub(driver, 'unzipApp').resolves('/tmp/unzipped/bundle.apks');

      const result = await onPostConfigureApp.call(driver, {
        appPath: '/tmp/archive.zip',
        isUrl: false,
        originalAppLink: '/tmp/archive.zip',
      });

      assert.deepStrictEqual(result, {appPath: '/tmp/unzipped/bundle.apks'});
      assert.strictEqual(unzipStub.calledOnceWithExactly('/tmp/archive.zip'), true);
      assert.strictEqual(checkCertStub.calledOnceWithExactly('/tmp/unzipped/bundle.apks'), true);
      assert.strictEqual(extractStub.called, false);
    });

    it('should skip checkApkCert for .apks when noSign is true', async function () {
      driver.opts.noSign = true;
      const checkCertStub = sandbox.stub(driver.adb, 'checkApkCert');
      const extractStub = sandbox.stub(driver.adb, 'extractUniversalApk');

      const result = await onPostConfigureApp.call(driver, {
        appPath: '/tmp/app.apks',
        isUrl: false,
        originalAppLink: '/tmp/app.apks',
      });

      assert.strictEqual(result, undefined);
      assert.strictEqual(checkCertStub.called, false);
      assert.strictEqual(extractStub.called, false);
    });
  });

  describe('initAUT', function () {
    it('should allow both .apk and .apks extensions for otherApps', async function () {
      driver.opts = {
        appPackage: 'io.appium.test',
        otherApps: '["/tmp/extra.apks"]',
        skipUninstall: true,
        skipServerInstallation: true,
      } as any;
      const configureAppStub = sandbox.stub().resolves('/tmp/extra.apks');
      driver.helpers = {...driver.helpers, configureApp: configureAppStub};
      const installOtherApksStub = sandbox.stub(driver, 'installOtherApks').resolves();
      sandbox.stub(driver.adb, 'addToDeviceIdleWhitelist').resolves();

      await initAUT.call(driver);

      assert.strictEqual(configureAppStub.calledOnce, true);
      assert.deepStrictEqual(configureAppStub.firstCall.args, ['/tmp/extra.apks', [APK_EXT, APKS_EXT]]);
      assert.strictEqual(installOtherApksStub.calledOnceWithExactly(['/tmp/extra.apks']), true);
    });
  });
});

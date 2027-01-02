import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {describe, it, beforeEach, afterEach} from 'node:test';

import {ADB} from 'appium-adb';
import {fs as supportFs, zip} from 'appium/support.js';
import sinon from 'sinon';

import {initAUT, onPostConfigureApp, unzipApp} from '../../../lib/commands/app-install.js';
import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

const APP_PACKAGE = 'io.appium.android.apis';

/** Creates a real .zip archive at zipPath with the given relative file paths and contents. */
async function makeZip(zipPath: string, entries: Record<string, string>): Promise<void> {
  const srcDir = await fs.mkdtemp(path.join(os.tmpdir(), 'espresso-zip-src-'));
  try {
    for (const [relPath, content] of Object.entries(entries)) {
      await fs.mkdir(path.dirname(path.join(srcDir, relPath)), {recursive: true});
      await fs.writeFile(path.join(srcDir, relPath), content);
    }
    await zip.toArchive(zipPath, {cwd: srcDir});
  } finally {
    await fs.rm(srcDir, {recursive: true, force: true});
  }
}

/** A cache entry shaped like the ones base-driver stores for a post-processed package */
async function cacheEntry(packageHash: string, fullPath: string) {
  return {
    packageHash,
    integrity: {file: await supportFs.hash(fullPath)},
    timestamp: 1765700000000,
    fullPath,
  };
}

describe('app-install', function () {
  let driver: EspressoDriver;
  let tmpDir: string;
  const unzipRoots: string[] = [];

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
    while (unzipRoots.length > 0) {
      await fs.rm(unzipRoots.pop()!, {recursive: true, force: true});
    }
  });

  describe('appOnDevice', function () {
    it('should be true for a package name without an app', function () {
      driver.opts = {appPackage: APP_PACKAGE} as any;
      assert.strictEqual(driver.appOnDevice, true);
    });

    it('should be false when the app capability is set', function () {
      driver.opts = {app: path.join(tmpDir, 'ApiDemos-debug.apk'), appPackage: APP_PACKAGE} as any;
      assert.strictEqual(driver.appOnDevice, false);
    });

    it('should be false without appPackage', function () {
      driver.opts = {} as any;
      assert.strictEqual(driver.appOnDevice, false);
    });

    it('should be false when appPackage is not a package name', function () {
      driver.opts = {appPackage: 'ApiDemos'} as any;
      assert.strictEqual(driver.appOnDevice, false);
    });
  });

  describe('unzipApp', function () {
    it('should return the least nested .apk or .aab and ignore other files', async function () {
      const zipPath = path.join(tmpDir, 'ApiDemos.zip');
      await makeZip(zipPath, {
        'README.txt': 'readme',
        'bundle.apks': 'apks-bytes',
        'bundle.xapk': 'xapk-bytes',
        'build/outputs/apk/debug/app-debug.apk': 'nested-apk-bytes',
        'release/app-release.aab': 'aab-bytes',
      });
      driver.opts = {app: zipPath} as any;
      // fs.glob does not guarantee any order: list the deepest match first
      const glob = supportFs.glob.bind(supportFs) as (pattern: string, opts: {cwd: string}) => Promise<string[]>;
      const deepestFirst = async (pattern: string, opts: {cwd: string}) =>
        (await glob(pattern, opts)).toSorted((x, y) => y.split(path.sep).length - x.split(path.sep).length);
      sandbox.stub(supportFs, 'glob').callsFake(deepestFirst as typeof supportFs.glob);

      const result = await unzipApp.call(driver, zipPath);
      unzipRoots.push(path.dirname(path.dirname(result)));

      assert.strictEqual(path.basename(result), 'app-release.aab');
      assert.strictEqual(path.basename(path.dirname(result)), 'release');
      assert.strictEqual(await fs.readFile(result, 'utf8'), 'aab-bytes');
    });

    it('should throw with the app capability value and remove the temp dir when the archive has no .apk or .aab', async function () {
      const zipPath = path.join(tmpDir, 'downloaded.zip');
      await makeZip(zipPath, {'bundle.apks': 'apks-bytes', 'README.txt': 'readme'});
      driver.opts = {app: 'https://example.com/builds/ApiDemos.zip'} as any;
      const appiumTmpDir = process.env.APPIUM_TMP_DIR;
      const extractParent = path.join(tmpDir, 'extract-parent');
      await fs.mkdir(extractParent, {recursive: true});
      process.env.APPIUM_TMP_DIR = extractParent;
      try {
        await assert.rejects(unzipApp.call(driver, zipPath), (err: Error) =>
          err.message.includes('https://example.com/builds/ApiDemos.zip'),
        );
        assert.deepEqual(await fs.readdir(extractParent), []);
      } finally {
        if (appiumTmpDir === undefined) {
          delete process.env.APPIUM_TMP_DIR;
        } else {
          process.env.APPIUM_TMP_DIR = appiumTmpDir;
        }
      }
    });

    it('should remove the temp dir and preserve the original error when extraction fails', async function () {
      const zipPath = path.join(tmpDir, 'corrupt.zip');
      await fs.writeFile(zipPath, 'not-a-zip');
      const appiumTmpDir = process.env.APPIUM_TMP_DIR;
      const extractParent = path.join(tmpDir, 'extract-fail-parent');
      await fs.mkdir(extractParent, {recursive: true});
      process.env.APPIUM_TMP_DIR = extractParent;
      try {
        await assert.rejects(unzipApp.call(driver, zipPath), /zip|archive|end of central directory/i);
        assert.deepEqual(await fs.readdir(extractParent), []);
      } finally {
        if (appiumTmpDir === undefined) {
          delete process.env.APPIUM_TMP_DIR;
        } else {
          process.env.APPIUM_TMP_DIR = appiumTmpDir;
        }
      }
    });

    it('should warn and preserve the original error when temp dir cleanup fails with a non-Error value', async function () {
      const zipPath = path.join(tmpDir, 'empty.zip');
      await makeZip(zipPath, {'README.txt': 'readme'});
      driver.opts = {app: zipPath} as any;
      const warnStub = sandbox.stub(driver.log, 'warn');
      sandbox.stub(supportFs, 'rimraf').callsFake(async () => {
        throw 'disk busy';
      });
      const appiumTmpDir = process.env.APPIUM_TMP_DIR;
      const extractParent = path.join(tmpDir, 'extract-cleanup-fail');
      await fs.mkdir(extractParent, {recursive: true});
      process.env.APPIUM_TMP_DIR = extractParent;
      try {
        await assert.rejects(unzipApp.call(driver, zipPath), /did not have any/);
        sinon.assert.calledOnce(warnStub);
        assert.match(warnStub.firstCall.args[0], /disk busy/);
      } finally {
        if (appiumTmpDir === undefined) {
          delete process.env.APPIUM_TMP_DIR;
        } else {
          process.env.APPIUM_TMP_DIR = appiumTmpDir;
        }
      }
    });
  });

  describe('onPostConfigureApp', function () {
    let checkApkCertStub: sinon.SinonStub;
    let signStub: sinon.SinonStub;
    let extractStub: sinon.SinonStub;
    let extractedApkPath: string;

    beforeEach(async function () {
      extractedApkPath = path.join(tmpDir, 'universal.apk');
      await fs.writeFile(extractedApkPath, 'universal-apk-bytes');
      checkApkCertStub = sandbox.stub(driver.adb, 'checkApkCert').resolves(false);
      signStub = sandbox.stub(driver.adb, 'sign').resolves();
      extractStub = sandbox.stub(driver.adb, 'extractUniversalApk').resolves(extractedApkPath);
    });

    it('should return nothing and not touch the package without appPath', async function () {
      assert.strictEqual(await onPostConfigureApp.call(driver, {isUrl: false} as any), undefined);
      assert.strictEqual(checkApkCertStub.called, false);
      assert.strictEqual(extractStub.called, false);
    });

    it('should sign a local .apk with a wrong certificate and not cache it', async function () {
      const apkPath = path.join(tmpDir, 'ApiDemos-debug.apk');
      await fs.writeFile(apkPath, 'apk-bytes');

      const result = await onPostConfigureApp.call(driver, {appPath: apkPath, isUrl: false} as any);

      assert.strictEqual(result, undefined);
      assert.strictEqual(checkApkCertStub.calledOnceWithExactly(apkPath), true);
      assert.strictEqual(signStub.calledOnceWithExactly(apkPath), true);
      assert.strictEqual(extractStub.called, false);
      assert.strictEqual(await supportFs.exists(apkPath), true);
    });

    it('should not sign a local .apk whose certificate is already correct', async function () {
      const apkPath = path.join(tmpDir, 'ApiDemos-debug.apk');
      await fs.writeFile(apkPath, 'apk-bytes');
      checkApkCertStub.resolves(true);

      await onPostConfigureApp.call(driver, {appPath: apkPath, isUrl: false} as any);

      assert.strictEqual(checkApkCertStub.calledOnceWithExactly(apkPath), true);
      assert.strictEqual(signStub.called, false);
    });

    it('should treat an upper case .APK extension as an .apk', async function () {
      const apkPath = path.join(tmpDir, 'ApiDemos-debug.APK');
      await fs.writeFile(apkPath, 'apk-bytes');

      const result = await onPostConfigureApp.call(driver, {appPath: apkPath, isUrl: false} as any);

      assert.strictEqual(result, undefined);
      assert.strictEqual(extractStub.called, false);
      assert.strictEqual(signStub.calledOnceWithExactly(apkPath), true);
    });

    it('should treat an upper case .AAB extension as an .aab', async function () {
      const aabPath = path.join(tmpDir, 'app-release.AAB');
      await fs.writeFile(aabPath, 'aab-bytes');

      const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: false} as any);

      assert.deepEqual(result, {appPath: extractedApkPath});
      assert.strictEqual(extractStub.calledOnceWithExactly(aabPath), true);
    });

    it('should neither check nor sign the certificate when noSign is set', async function () {
      const apkPath = path.join(tmpDir, 'ApiDemos-debug.apk');
      await fs.writeFile(apkPath, 'apk-bytes');
      driver.opts = {noSign: true} as any;
      const infoStub = sandbox.stub(driver.log, 'info');

      await onPostConfigureApp.call(driver, {appPath: apkPath, isUrl: false} as any);

      assert.strictEqual(checkApkCertStub.called, false);
      assert.strictEqual(signStub.called, false);
      sinon.assert.calledWithMatch(infoStub, sinon.match('noSign'));
    });

    it('should cache a downloaded .apk as is and sign it', async function () {
      const apkPath = path.join(tmpDir, 'downloaded.apk');
      await fs.writeFile(apkPath, 'apk-bytes');

      const result = await onPostConfigureApp.call(driver, {appPath: apkPath, isUrl: true} as any);

      assert.deepEqual(result, {appPath: apkPath});
      assert.strictEqual(extractStub.called, false);
      assert.strictEqual(signStub.calledOnceWithExactly(apkPath), true);
      assert.strictEqual(await supportFs.exists(apkPath), true);
    });

    it('should convert .aab to a universal .apk and sign it', async function () {
      const aabPath = path.join(tmpDir, 'app.aab');
      await fs.writeFile(aabPath, 'aab-bytes');

      const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: false} as any);

      assert.deepEqual(result, {appPath: extractedApkPath});
      assert.strictEqual(extractStub.calledOnceWithExactly(aabPath), true);
      assert.strictEqual(signStub.calledOnceWithExactly(extractedApkPath), true);
      assert.strictEqual(await supportFs.exists(aabPath), true);
    });

    it('should delete a downloaded .aab after converting it', async function () {
      const aabPath = path.join(tmpDir, 'downloaded.aab');
      await fs.writeFile(aabPath, 'aab-bytes');

      const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: true} as any);

      assert.deepEqual(result, {appPath: extractedApkPath});
      assert.strictEqual(extractStub.calledOnceWithExactly(aabPath), true);
      assert.strictEqual(await supportFs.exists(aabPath), false);
      assert.strictEqual(signStub.calledOnceWithExactly(extractedApkPath), true);
    });

    it('should cache the .apk unzipped from a local .zip, remove the extracted dir, and keep the archive', async function () {
      const zipPath = path.join(tmpDir, 'ApiDemos.zip');
      await makeZip(zipPath, {'ApiDemos-debug.apk': 'zipped-apk-bytes', 'README.txt': 'readme'});
      const appiumTmpDir = process.env.APPIUM_TMP_DIR;
      const extractParent = path.join(tmpDir, 'zip-apk-extract-parent');
      await fs.mkdir(extractParent, {recursive: true});
      process.env.APPIUM_TMP_DIR = extractParent;
      try {
        const result = await onPostConfigureApp.call(driver, {appPath: zipPath, isUrl: false} as any);
        unzipRoots.push(result!.appPath);

        assert.match(
          path.basename(result!.appPath),
          /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.apk$/i,
        );
        assert.strictEqual(await fs.readFile(result!.appPath, 'utf8'), 'zipped-apk-bytes');
        assert.deepEqual(await fs.readdir(extractParent), [path.basename(result!.appPath)]);
        assert.strictEqual(extractStub.called, false);
        assert.strictEqual(signStub.calledOnceWithExactly(result!.appPath), true);
        assert.strictEqual(await supportFs.exists(zipPath), true);
      } finally {
        if (appiumTmpDir === undefined) {
          delete process.env.APPIUM_TMP_DIR;
        } else {
          process.env.APPIUM_TMP_DIR = appiumTmpDir;
        }
      }
    });

    it('should delete a downloaded .zip after unzipping it', async function () {
      const zipPath = path.join(tmpDir, 'downloaded.zip');
      await makeZip(zipPath, {'ApiDemos-debug.apk': 'zipped-apk-bytes'});

      const result = await onPostConfigureApp.call(driver, {appPath: zipPath, isUrl: true} as any);
      unzipRoots.push(result!.appPath);

      assert.match(
        path.basename(result!.appPath),
        /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.apk$/i,
      );
      assert.strictEqual(await supportFs.exists(zipPath), false);
    });

    it('should convert the .aab unzipped from a .zip and delete the unzipped .aab', async function () {
      const zipPath = path.join(tmpDir, 'bundle.zip');
      await makeZip(zipPath, {'app-release.aab': 'zipped-aab-bytes'});

      const result = await onPostConfigureApp.call(driver, {appPath: zipPath, isUrl: false} as any);

      assert.deepEqual(result, {appPath: extractedApkPath});
      assert.strictEqual(extractStub.calledOnce, true);
      const unzippedAabPath: string = extractStub.firstCall.args[0];
      unzipRoots.push(path.dirname(unzippedAabPath));
      assert.strictEqual(path.basename(unzippedAabPath), 'app-release.aab');
      assert.strictEqual(await supportFs.exists(unzippedAabPath), false);
      assert.strictEqual(signStub.calledOnceWithExactly(extractedApkPath), true);
      assert.strictEqual(await supportFs.exists(zipPath), true);
    });

    it('should delete the extracted temp dir when extractUniversalApk fails and preserve the local .zip', async function () {
      const zipPath = path.join(tmpDir, 'bundle.zip');
      await makeZip(zipPath, {'release/app-release.aab': 'zipped-aab-bytes', 'README.txt': 'readme'});
      extractStub.rejects(new Error('bundletool failed'));

      await assert.rejects(
        onPostConfigureApp.call(driver, {appPath: zipPath, isUrl: false} as any),
        /bundletool failed/,
      );

      assert.strictEqual(extractStub.calledOnce, true);
      const unzippedAabPath: string = extractStub.firstCall.args[0];
      const extractedRoot = path.dirname(path.dirname(unzippedAabPath));
      assert.strictEqual(await supportFs.exists(extractedRoot), false);
      assert.strictEqual(await supportFs.exists(zipPath), true);
    });

    it('should delete the extracted temp dir and moved .apk when signing an unzipped .apk fails', async function () {
      const zipPath = path.join(tmpDir, 'ApiDemos.zip');
      await makeZip(zipPath, {'apk/ApiDemos-debug.apk': 'zipped-apk-bytes', 'README.txt': 'readme'});
      signStub.rejects(new Error('signing failed'));
      const appiumTmpDir = process.env.APPIUM_TMP_DIR;
      const extractParent = path.join(tmpDir, 'zip-apk-sign-fail-parent');
      await fs.mkdir(extractParent, {recursive: true});
      process.env.APPIUM_TMP_DIR = extractParent;
      try {
        await assert.rejects(
          onPostConfigureApp.call(driver, {appPath: zipPath, isUrl: false} as any),
          /signing failed/,
        );

        const movedApkPath: string = signStub.firstCall.args[0];
        assert.strictEqual(await supportFs.exists(movedApkPath), false);
        assert.deepEqual(await fs.readdir(extractParent), []);
        assert.strictEqual(await supportFs.exists(zipPath), true);
      } finally {
        if (appiumTmpDir === undefined) {
          delete process.env.APPIUM_TMP_DIR;
        } else {
          process.env.APPIUM_TMP_DIR = appiumTmpDir;
        }
      }
    });

    it('should delete a downloaded .apk when signing fails', async function () {
      const apkPath = path.join(tmpDir, 'downloaded-sign-fail.apk');
      await fs.writeFile(apkPath, 'apk-bytes');
      signStub.rejects(new Error('signing failed'));

      await assert.rejects(onPostConfigureApp.call(driver, {appPath: apkPath, isUrl: true} as any), /signing failed/);

      assert.strictEqual(await supportFs.exists(apkPath), false);
    });

    it('should delete a downloaded .zip when unzipApp fails', async function () {
      const zipPath = path.join(tmpDir, 'downloaded-empty.zip');
      await makeZip(zipPath, {'README.txt': 'readme'});

      await assert.rejects(onPostConfigureApp.call(driver, {appPath: zipPath, isUrl: true} as any), /did not have any/);

      assert.strictEqual(await supportFs.exists(zipPath), false);
    });

    describe('cachedAppInfo', function () {
      let aabPath: string;
      let cachedApkPath: string;

      beforeEach(async function () {
        aabPath = path.join(tmpDir, 'app.aab');
        await fs.writeFile(aabPath, 'aab-bytes');
        cachedApkPath = path.join(tmpDir, 'cached-universal.apk');
        await fs.writeFile(cachedApkPath, 'cached-apk-bytes');
      });

      it('should reuse the cached .apk when the package hash matches and the file exists', async function () {
        const cachedAppInfo = await cacheEntry(await supportFs.hash(aabPath), cachedApkPath);

        const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: false, cachedAppInfo} as any);

        assert.deepEqual(result, {appPath: cachedApkPath});
        assert.strictEqual(extractStub.called, false);
        assert.strictEqual(checkApkCertStub.called, false);
        assert.strictEqual(signStub.called, false);
      });

      it('should delete a freshly downloaded app on a cache hit when it differs from cachedAppInfo.fullPath', async function () {
        const cachedAppInfo = await cacheEntry(await supportFs.hash(aabPath), cachedApkPath);

        const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: true, cachedAppInfo} as any);

        assert.deepEqual(result, {appPath: cachedApkPath});
        assert.strictEqual(await supportFs.exists(aabPath), false);
        assert.strictEqual(await supportFs.exists(cachedApkPath), true);
      });

      it('should keep the cached app on a cache hit when isUrl is true and appPath matches cachedAppInfo.fullPath', async function () {
        const cachedAppInfo = await cacheEntry(await supportFs.hash(cachedApkPath), cachedApkPath);

        const result = await onPostConfigureApp.call(driver, {
          appPath: cachedApkPath,
          isUrl: true,
          cachedAppInfo,
        } as any);

        assert.deepEqual(result, {appPath: cachedApkPath});
        assert.strictEqual(await supportFs.exists(cachedApkPath), true);
      });

      it('should convert the package again when the package hash differs', async function () {
        const olderHash = createHash('sha1').update('older-aab-bytes').digest('hex');
        const cachedAppInfo = await cacheEntry(olderHash, cachedApkPath);

        const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: false, cachedAppInfo} as any);

        assert.deepEqual(result, {appPath: extractedApkPath});
        assert.strictEqual(extractStub.calledOnceWithExactly(aabPath), true);
      });

      it('should convert the package again when the cached file does not exist anymore', async function () {
        const cachedAppInfo = await cacheEntry(await supportFs.hash(aabPath), cachedApkPath);
        await fs.rm(cachedApkPath);

        const result = await onPostConfigureApp.call(driver, {appPath: aabPath, isUrl: false, cachedAppInfo} as any);

        assert.deepEqual(result, {appPath: extractedApkPath});
        assert.strictEqual(extractStub.calledOnceWithExactly(aabPath), true);
      });
    });
  });

  describe('initAUT', function () {
    let uninstallOtherPackagesStub: sinon.SinonStub;
    let resetAUTStub: sinon.SinonStub;
    let installAUTStub: sinon.SinonStub;
    let uninstallApkStub: sinon.SinonStub;
    let installTestApkStub: sinon.SinonStub;
    let whitelistStub: sinon.SinonStub;

    beforeEach(function () {
      uninstallOtherPackagesStub = sandbox.stub(driver, 'uninstallOtherPackages').resolves();
      resetAUTStub = sandbox.stub(driver, 'resetAUT').resolves();
      installAUTStub = sandbox.stub(driver, 'installAUT').resolves();
      uninstallApkStub = sandbox.stub(driver.adb, 'uninstallApk').resolves(true);
      whitelistStub = sandbox.stub(driver.adb, 'addToDeviceIdleWhitelist').resolves(true);
      installTestApkStub = sandbox.stub().resolves();
      driver.espresso = {installTestApk: installTestApkStub} as any;
    });

    it('should uninstall the AUT, install the app and the server, then whitelist the server packages', async function () {
      driver.opts = {app: path.join(tmpDir, 'ApiDemos-debug.apk'), appPackage: APP_PACKAGE} as any;

      await initAUT.call(driver);

      assert.strictEqual(uninstallApkStub.calledOnceWithExactly(APP_PACKAGE), true);
      assert.strictEqual(installAUTStub.calledOnce, true);
      assert.strictEqual(installTestApkStub.calledOnce, true);
      assert.strictEqual(
        whitelistStub.calledOnceWithExactly('io.appium.settings', 'io.appium.espressoserver.test'),
        true,
      );
      sinon.assert.callOrder(uninstallApkStub, installAUTStub, installTestApkStub, whitelistStub);
      assert.strictEqual(uninstallOtherPackagesStub.called, false);
      assert.strictEqual(resetAUTStub.called, false);
    });

    it('should uninstall other packages first and keep the settings and server packages', async function () {
      driver.opts = {
        app: path.join(tmpDir, 'ApiDemos-debug.apk'),
        appPackage: APP_PACKAGE,
        uninstallOtherPackages: '["com.example.first","com.example.second"]',
      } as any;

      await initAUT.call(driver);

      assert.strictEqual(
        uninstallOtherPackagesStub.calledOnceWithExactly(
          ['com.example.first', 'com.example.second'],
          ['io.appium.settings', 'io.appium.espressoserver.test'],
        ),
        true,
      );
      sinon.assert.callOrder(uninstallOtherPackagesStub, uninstallApkStub);
    });

    it('should install otherApps after uninstalling other packages and before the AUT', async function () {
      const helperApkPath = path.join(tmpDir, 'helper.apk');
      await fs.writeFile(helperApkPath, 'apk-bytes');
      driver.opts = {
        app: path.join(tmpDir, 'ApiDemos-debug.apk'),
        appPackage: APP_PACKAGE,
        uninstallOtherPackages: 'com.example.first',
        otherApps: helperApkPath,
      } as any;
      const installOtherApksStub = sandbox.stub(driver, 'installOtherApks').resolves();

      await initAUT.call(driver);

      assert.strictEqual(installOtherApksStub.calledOnceWithExactly([helperApkPath]), true);
      sinon.assert.callOrder(uninstallOtherPackagesStub, installOtherApksStub, uninstallApkStub, installAUTStub);
    });

    it('should reject fullReset without an app before uninstalling the AUT or installing the server', async function () {
      driver.opts = {appPackage: APP_PACKAGE, fullReset: true} as any;

      await assert.rejects(initAUT.call(driver), /fastReset/);
      assert.strictEqual(resetAUTStub.called, false);
      assert.strictEqual(uninstallApkStub.called, false);
      assert.strictEqual(installTestApkStub.called, false);
    });

    it('should reset the installed app with fastReset and no app, then skip installing the AUT', async function () {
      driver.opts = {appPackage: APP_PACKAGE, fastReset: true} as any;

      await initAUT.call(driver);

      assert.strictEqual(resetAUTStub.calledOnceWithExactly(), true);
      assert.strictEqual(installAUTStub.called, false);
      sinon.assert.callOrder(resetAUTStub, uninstallApkStub, installTestApkStub);
    });

    it('should not reset the installed app without fastReset and no app', async function () {
      driver.opts = {appPackage: APP_PACKAGE} as any;

      await initAUT.call(driver);

      assert.strictEqual(resetAUTStub.called, false);
      assert.strictEqual(installAUTStub.called, false);
      assert.strictEqual(installTestApkStub.calledOnce, true);
    });

    it('should reject a missing appPackage before uninstalling the AUT or installing the server', async function () {
      driver.opts = {app: path.join(tmpDir, 'ApiDemos-debug.apk')} as any;

      await assert.rejects(initAUT.call(driver), /appPackage/);
      assert.strictEqual(uninstallApkStub.called, false);
      assert.strictEqual(installAUTStub.called, false);
      assert.strictEqual(installTestApkStub.called, false);
    });

    it('should keep the installed AUT with skipUninstall', async function () {
      driver.opts = {app: path.join(tmpDir, 'ApiDemos-debug.apk'), appPackage: APP_PACKAGE, skipUninstall: true} as any;

      await initAUT.call(driver);

      assert.strictEqual(uninstallApkStub.called, false);
      assert.strictEqual(installAUTStub.calledOnce, true);
    });

    it('should not install the server with skipServerInstallation', async function () {
      driver.opts = {appPackage: APP_PACKAGE, skipServerInstallation: true} as any;

      await initAUT.call(driver);

      assert.strictEqual(installTestApkStub.called, false);
      assert.strictEqual(whitelistStub.calledOnce, true);
    });

    describe('Doze whitelist failure', function () {
      // The command line as teen_process reports it for appium-adb addToDeviceIdleWhitelist
      const ADB_CMD =
        '/opt/android-sdk/platform-tools/adb -P 5037 -s emulator-5554 shell ' +
        'dumpsys deviceidle whitelist +io.appium.settings \\; ' +
        'dumpsys deviceidle whitelist +io.appium.espressoserver.test \\;';
      let warnStub: sinon.SinonStub;

      beforeEach(function () {
        driver.opts = {appPackage: APP_PACKAGE} as any;
        warnStub = sandbox.stub(driver.log, 'warn');
      });

      it('should warn with the adb stderr and finish', async function () {
        const stderr = "error: device 'emulator-5554' not found\n";
        whitelistStub.rejects(
          Object.assign(
            new Error(
              `Error executing adbExec. Original error: 'Command '${ADB_CMD}' exited with code 1'; ` +
                `Command output: ${stderr}`,
            ),
            {stdout: '', stderr, code: 1},
          ),
        );

        await initAUT.call(driver);

        assert.strictEqual(warnStub.calledOnce, true);
        const warning: string = warnStub.firstCall.args[0];
        assert.ok(warning.includes(stderr), warning);
        assert.ok(!warning.includes('Error executing adbExec'), warning);
      });

      it('should warn with the error message when stderr is empty', async function () {
        const error = Object.assign(
          new Error(
            `Error executing adbExec. Original error: 'Command '${ADB_CMD}' exited with code 1'; ` +
              `Command output: Unknown command: whitelist`,
          ),
          {stdout: 'Unknown command: whitelist', stderr: '', code: 1},
        );
        whitelistStub.rejects(error);

        await initAUT.call(driver);

        assert.strictEqual(warnStub.calledOnce, true);
        assert.ok(warnStub.firstCall.args[0].includes(error.message), warnStub.firstCall.args[0]);
      });

      it('should warn with the error message when the error has no stderr', async function () {
        const error = new Error('Could not find a connected Android device in 20000ms');
        whitelistStub.rejects(error);

        await initAUT.call(driver);

        assert.strictEqual(warnStub.calledOnce, true);
        assert.ok(warnStub.firstCall.args[0].includes(error.message), warnStub.firstCall.args[0]);
      });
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

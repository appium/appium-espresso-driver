import {randomUUID} from 'node:crypto';
import path from 'node:path';

import type {PostProcessOptions, PostProcessResult, CachedAppInfo} from '@appium/types';
import {utils} from 'appium-android-driver';
import {fs, tempDir, zip} from 'appium/support.js';
import {asyncmap} from 'asyncbox';
import {SETTINGS_HELPER_ID} from 'io.appium.settings';

import {validateResetOptions} from '../capabilities/session.js';
import type {EspressoDriver} from '../driver.js';
import {isPlainObject} from '../utils/index.js';
import {TEST_APK_PKG} from './server/constants.js';

declare module '../driver.js' {
  interface EspressoDriver {
    unzipApp(...args: Parameters<typeof unzipApp>): ReturnType<typeof unzipApp>;
    onPostConfigureApp(...args: Parameters<typeof onPostConfigureApp>): ReturnType<typeof onPostConfigureApp>;
    initAUT(...args: Parameters<typeof initAUT>): ReturnType<typeof initAUT>;
  }
}

export const APK_EXT = '.apk';
export const AAB_EXT = '.aab';
export const APKS_EXT = '.apks';
export const SUPPORTED_EXTENSIONS = [APK_EXT, AAB_EXT];

/** Cached app entry with integrity path (narrower than {@link CachedAppInfo}). */
export type StrictCachedAppInfo = CachedAppInfo & {fullPath: string};

/** Whether the session targets an app already installed on the device (no app path). */
export function isAppOnDevice(driver: EspressoDriver): boolean {
  const appPackage = driver.opts.appPackage;
  return !driver.opts.app && !!appPackage && driver.helpers.isPackageOrBundle(appPackage);
}

/**
 * Unzip the given app path and return the first package that has SUPPORTED_EXTENSIONS
 * in the archived file.
 *
 * @param appPath The path to app file.
 * @returns The path to an unzipped app file path.
 * @throws If the zip did not have any SUPPORTED_EXTENSIONS packages.
 */
export async function unzipApp(this: EspressoDriver, appPath: string): Promise<string> {
  return (await unzipToTempDir(this, appPath)).unzippedAppPath;
}

/** Post-processes configured apps and reuses a valid cache entry when possible. */
export async function onPostConfigureApp(
  this: EspressoDriver,
  opts: PostProcessOptions,
): Promise<PostProcessResult | undefined> {
  const {cachedAppInfo, isUrl, appPath} = opts;
  if (!appPath) {
    return undefined;
  }

  const isApk = hasApkExt(appPath);
  const shouldResultAppPathBeCached = !isApk || (isApk && isUrl);

  const cachedPath = await findCachedAppPath(this, appPath, cachedAppInfo);
  if (cachedPath !== null) {
    if (isUrl && appPath !== cachedPath) {
      await safeRimraf(this, appPath, 'downloaded app');
    }
    return shouldResultAppPathBeCached ? {appPath: cachedPath} : undefined;
  }

  if (!shouldResultAppPathBeCached) {
    await presignApp(this, appPath);
    return undefined;
  }

  const pathInCache = await buildCachedApp(this, appPath, Boolean(isUrl), isApk);
  return {appPath: pathInCache};
}

/** Prepare the application under test on the device. */
export async function initAUT(this: EspressoDriver): Promise<void> {
  validateResetOptions(this.opts, this.log);
  if (this.opts.uninstallOtherPackages) {
    await this.uninstallOtherPackages(utils.parseArray(this.opts.uninstallOtherPackages), [
      SETTINGS_HELPER_ID,
      TEST_APK_PKG,
    ]);
  }

  // Install any "otherApps" that were specified in caps
  if (this.opts.otherApps) {
    let otherApps;
    try {
      otherApps = utils.parseArray(this.opts.otherApps);
    } catch (e) {
      throw this.log.errorWithException(`Could not parse "otherApps" capability: ${(e as Error).message}`);
    }
    const configuredApps = await asyncmap(otherApps, (app) => this.helpers.configureApp(app, [APK_EXT, APKS_EXT]), {
      concurrency: 3,
    });
    await this.installOtherApks(configuredApps);
  }

  if (!this.opts.app) {
    this.log.debug('No app capability. Assuming it is already on the device');
    if (this.opts.fastReset) {
      await this.resetAUT();
    }
  }

  const appPackage = this.opts.appPackage;
  if (!appPackage) {
    throw this.log.errorWithException('appPackage is required');
  }

  if (!this.opts.skipUninstall) {
    await this.adb.uninstallApk(appPackage);
  }
  if (this.opts.app) {
    await this.installAUT();
  }
  if (this.opts.skipServerInstallation) {
    this.log.debug('skipServerInstallation capability is set. Not installig espresso-server');
  } else {
    await this.espresso.installTestApk();
  }

  try {
    await this.adb.addToDeviceIdleWhitelist(SETTINGS_HELPER_ID, TEST_APK_PKG);
  } catch (e: unknown) {
    const stderr =
      typeof e === 'object' && e !== null && 'stderr' in e && typeof (e as {stderr: unknown}).stderr === 'string'
        ? (e as {stderr: string}).stderr
        : undefined;
    const message = e instanceof Error ? e.message : String(e);
    this.log.warn(`Cannot add server packages to the Doze whitelist. Original error: ` + (stderr || message));
  }
}

function hasApkExt(filePath: string): boolean {
  return filePath.toLowerCase().endsWith(APK_EXT);
}

function hasAabExt(filePath: string): boolean {
  return filePath.toLowerCase().endsWith(AAB_EXT);
}

/**
 * Extract `appPath` into a new temporary directory and return both the root
 * directory and the first supported package inside it.
 */
async function unzipToTempDir(
  driver: EspressoDriver,
  appPath: string,
): Promise<{tmpRoot: string; unzippedAppPath: string}> {
  const tmpRoot = await tempDir.openDir();
  try {
    await zip.extractAllTo(appPath, tmpRoot);

    const globPattern = `**/*.+(${SUPPORTED_EXTENSIONS.map((ext) => ext.replace(/^\./, '')).join('|')})`;
    const sortedBundleItems = (
      await fs.glob(globPattern, {
        cwd: tmpRoot,
      })
    ).sort((a, b) => a.split(path.sep).length - b.split(path.sep).length);
    if (sortedBundleItems.length === 0) {
      throw driver.log.errorWithException(
        `${driver.opts.app} did not have any of '${SUPPORTED_EXTENSIONS.join(', ')}' ` +
          `extension packages. Please make sure the provided .zip archive contains at ` +
          `least one valid application package.`,
      );
    }
    const unzippedAppPath = path.join(tmpRoot, sortedBundleItems[0]);
    driver.log.debug(`'${unzippedAppPath}' is the unzipped file from '${appPath}'`);
    return {tmpRoot, unzippedAppPath};
  } catch (err) {
    await safeRimraf(driver, tmpRoot, 'temporary directory');
    throw err;
  }
}

async function safeRimraf(driver: EspressoDriver, targetPath: string, label: string): Promise<void> {
  try {
    await fs.rimraf(targetPath);
  } catch (cleanupErr) {
    const message = cleanupErr instanceof Error ? cleanupErr.message : String(cleanupErr);
    driver.log.warn(`Cannot clean up ${label} '${targetPath}': ${message}`);
  }
}

async function findCachedAppPath(
  driver: EspressoDriver,
  appPath: string,
  cachedAppInfo: unknown,
): Promise<string | null> {
  if (!isCachedAppInfo(cachedAppInfo)) {
    return null;
  }
  const packageHash = await fs.hash(appPath);
  if (packageHash === cachedAppInfo.packageHash && (await fs.exists(cachedAppInfo.fullPath))) {
    driver.log.info(`Using '${cachedAppInfo.fullPath}' which is cached from '${appPath}'`);
    return cachedAppInfo.fullPath;
  }
  return null;
}

async function presignApp(driver: EspressoDriver, appLocation: string): Promise<void> {
  if (driver.opts.noSign) {
    driver.log.info(
      'Skipping application signing because noSign capability is set to true. ' +
        'Having the application under test with improper signature/non-signed will cause ' +
        'Espresso automation startup failure.',
    );
  } else if (!(await driver.adb.checkApkCert(appLocation))) {
    await driver.adb.sign(appLocation);
  }
}

async function buildCachedApp(
  driver: EspressoDriver,
  appPath: string,
  isUrl: boolean,
  isApk: boolean,
): Promise<string> {
  let movedApkPath: string | undefined;
  try {
    let pathInCache: string;
    if (isApk) {
      pathInCache = appPath;
    } else if (hasAabExt(appPath)) {
      pathInCache = await driver.adb.extractUniversalApk(appPath);
    } else {
      const {tmpRoot, unzippedAppPath} = await unzipToTempDir(driver, appPath);
      try {
        if (hasApkExt(unzippedAppPath)) {
          const targetApkPath = path.join(
            path.dirname(tmpRoot),
            `${path.basename(unzippedAppPath, path.extname(unzippedAppPath))}-${randomUUID()}${APK_EXT}`,
          );
          await fs.mv(unzippedAppPath, targetApkPath);
          movedApkPath = targetApkPath;
          pathInCache = targetApkPath;
        } else {
          pathInCache = await driver.adb.extractUniversalApk(unzippedAppPath);
        }
      } finally {
        await safeRimraf(driver, tmpRoot, 'unzipped directory');
      }
    }

    if (pathInCache == null) {
      throw driver.log.errorWithException('Expected a cached app path after post-processing');
    }
    await presignApp(driver, pathInCache);
    return pathInCache;
  } catch (err) {
    if (movedApkPath !== undefined) {
      await safeRimraf(driver, movedApkPath, 'unzipped app');
    } else if (isUrl && isApk) {
      await safeRimraf(driver, appPath, 'downloaded app');
    }
    throw err;
  } finally {
    if (!isApk && isUrl) {
      await safeRimraf(driver, appPath, 'downloaded archive');
    }
  }
}

/** Type guard for cached app metadata shape. */
function isCachedAppInfo(value: unknown): value is StrictCachedAppInfo {
  return isPlainObject(value) && typeof value.packageHash === 'string' && typeof value.fullPath === 'string';
}

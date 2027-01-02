import {SocketAddress} from 'node:net';

import type {ADB} from 'appium-adb';
import {net, util} from 'appium/support.js';

import type {EspressoDriver} from '../../driver.js';
import {qualifyActivityName, getPackageInfo} from '../../utils/index.js';
import {DEVICE_PORT, SYSTEM_PORT_RANGE} from './constants.js';
import {EspressoRunner} from './runner.js';

// Matches the bind errors of adb independently of the localized OS error that may follow
const PORT_UNAVAILABLE = /cannot rebind|cannot bind (?:listener\b|'tcp:\d+')/i;

declare module '../../driver.js' {
  interface EspressoDriver {
    startEspressoSession(...args: Parameters<typeof startSession>): ReturnType<typeof startSession>;
    initEspressoServer(...args: Parameters<typeof initServer>): ReturnType<typeof initServer>;
  }
}

/**
 * Start an Espresso session: device setup, server install, and session launch.
 */
export async function startSession(this: EspressoDriver): Promise<void> {
  const {manifestPayload} = await getPackageInfo();
  this.log.info(`EspressoDriver version: ${manifestPayload.version}`);

  // Read https://github.com/appium/appium-android-driver/pull/461 what happens if there is no setHiddenApiPolicy for Android P+
  if ((await this.adb.getApiLevel()) >= 28) {
    // Android P
    this.log.warn('Relaxing hidden api policy');
    await this.adb.setHiddenApiPolicy('1', !!this.opts.ignoreHiddenApiPolicyError);
  }

  // get appPackage et al from manifest if necessary
  let appInfo = await this.getLaunchInfo();
  if (appInfo) {
    // and get it onto our 'opts' object so we use it from now on
    Object.assign(this.opts, appInfo);
  } else {
    appInfo = this.opts;
  }

  // start an avd, set the language/locale, pick an emulator, etc...
  if (util.hasValue(this.opts.gpsEnabled)) {
    this.log.info(`Trying to ${this.opts.gpsEnabled ? 'enable' : 'disable'} gps location provider`);
    await this.adb.toggleGPSLocationProvider(Boolean(this.opts.gpsEnabled));
  }
  if (this.opts.hideKeyboard) {
    this._originalIme = await this.adb.defaultIME();
  }
  await this.initDevice();

  // Default state is window animation disabled.
  await this.setWindowAnimationState(this.caps.disableWindowAnimation === false);

  // set actual device name, udid
  this.caps.deviceName = this.adb.curDeviceId;
  const {udid} = this.opts;
  if (!udid) {
    throw this.log.errorWithException('udid is required');
  }
  this.caps.deviceUDID = udid;

  // Prepare the device by forwarding the espresso port
  await forwardSystemPort(this);
  // set up the modified espresso server etc
  this.initEspressoServer();

  if (!this.opts.skipUnlock) {
    // unlock the device to prepare it for testing
    await this.unlock();
  } else {
    this.log.debug(`'skipUnlock' capability set, so skipping device unlock`);
  }

  // set up app under test
  // prepare our actual AUT, get it on the device, etc...
  await this.initAUT();

  //Adding AUT package name in the capabilities if package name not exist in caps
  if (!this.caps.appPackage) {
    this.caps.appPackage = appInfo.appPackage;
  }
  const appPackage = this.caps.appPackage;
  if (!appPackage) {
    throw this.log.errorWithException('appPackage is required');
  }
  if (!this.caps.appWaitPackage) {
    this.caps.appWaitPackage = appInfo.appWaitPackage || appInfo.appPackage || appPackage;
  }
  const appWaitPackage = this.caps.appWaitPackage;
  if (!appWaitPackage) {
    throw this.log.errorWithException('appWaitPackage is required');
  }
  if (this.caps.appActivity) {
    this.caps.appActivity = qualifyActivityName(this.caps.appActivity, appPackage);
  } else {
    const appActivity = appInfo.appActivity;
    if (!appActivity) {
      throw this.log.errorWithException('appActivity is required');
    }
    this.caps.appActivity = qualifyActivityName(appActivity, appPackage);
  }
  if (this.caps.appWaitActivity) {
    this.caps.appWaitActivity = qualifyActivityName(this.caps.appWaitActivity, appWaitPackage);
  } else {
    this.caps.appWaitActivity = qualifyActivityName(
      appInfo.appWaitActivity || appInfo.appActivity || this.caps.appActivity,
      appWaitPackage,
    );
  }

  // launch espresso and wait till its online and we have a session
  await this.espresso.startSession(this.caps);
  if (this.caps.autoLaunch === false) {
    this.log.info(`Not waiting for the application activity to start because 'autoLaunch' is disabled`);
  } else {
    await this.adb.waitForActivity(appWaitPackage, this.caps.appWaitActivity, this.opts.appWaitDuration);
  }
  // if we want to immediately get into a webview, set our context
  // appropriately
  if (this.opts.autoWebview) {
    await this.initWebview();
  }

  // now that everything has started successfully, turn on proxying so all
  // subsequent session requests go straight to/from espresso
  this.jwpProxyActive = true;

  await this.addDeviceInfoToCaps();
}

/**
 * Create the Espresso runner and wire proxy handlers on the driver.
 */
export function initServer(this: EspressoDriver): void {
  const {systemPort, tmpDir, appPackage} = this.opts;
  if (systemPort == null) {
    throw this.log.errorWithException('systemPort is required');
  }
  if (!tmpDir) {
    throw this.log.errorWithException('tmpDir is required');
  }
  if (!appPackage) {
    throw this.log.errorWithException('appPackage is required');
  }

  // now that we have package and activity, we can create an instance of
  // espresso with the appropriate data
  this.espresso = new EspressoRunner(this.log, {
    host: this.getAdbHost() || '127.0.0.1',
    systemPort,
    devicePort: DEVICE_PORT,
    adb: this.adb,
    tmpDir,
    appPackage,
    forceEspressoRebuild: !!this.opts.forceEspressoRebuild,
    espressoBuildConfig: this.opts.espressoBuildConfig,
    showGradleLog: !!this.opts.showGradleLog,
    serverLaunchTimeout: this.opts.espressoServerLaunchTimeout,
    androidInstallTimeout: this.opts.androidInstallTimeout,
    useKeystore: this.opts.useKeystore,
    keystorePath: this.opts.keystorePath,
    keystorePassword: this.opts.keystorePassword,
    keyAlias: this.opts.keyAlias,
    keyPassword: this.opts.keyPassword,
    disableSuppressAccessibilityService: this.opts.disableSuppressAccessibilityService,
    reqBasePath: this.basePath,
  });
  this.proxyReqRes = this.espresso.proxyReqRes.bind(this.espresso);
  this.proxyCommand = this.espresso.proxyCommand.bind(this.espresso);
}

/**
 * Tear down the Espresso server session and clear the runner reference.
 */
export async function teardown(driver: EspressoDriver): Promise<void> {
  if (driver.espresso) {
    // Instrumentation can already be running while activity or WebView setup is still pending.
    if (driver.jwpProxyActive || driver.espresso.instProcess?.isRunning) {
      await driver.espresso.deleteSession();
    }
    (driver as {espresso: EspressoRunner | null}).espresso = null;
  }
  driver.jwpProxyActive = false;
}

/**
 * Remove the ADB port forward for the Espresso server system port if this session has created it.
 */
export async function removePortForward(driver: EspressoDriver): Promise<void> {
  const {forwardedSystemPort} = driver;
  if (forwardedSystemPort) {
    driver.forwardedSystemPort = undefined;
    try {
      await driver.adb.removePortForward(forwardedSystemPort);
    } catch (error: unknown) {
      const message = error instanceof Error ? error.message : String(error);
      driver.log.warn(`Unable to remove port forward '${message}'`);
    }
  }
}

/** Forwards the requested system port, or a free one if none is requested, to the Espresso server. */
async function forwardSystemPort(driver: EspressoDriver): Promise<void> {
  const {systemPort} = driver.opts;
  if (systemPort) {
    await driver.adb.forwardPort(systemPort, DEVICE_PORT);
    driver.forwardedSystemPort = systemPort;
  } else {
    driver.forwardedSystemPort = await reserveSystemPort(driver.adb, driver.getAdbHost() || '127.0.0.1');
    driver.opts.systemPort = driver.forwardedSystemPort;
  }
  driver.log.debug(`Forwarded system port ${driver.forwardedSystemPort} to Espresso Server port ${DEVICE_PORT}`);
}

function isLoopbackHost(host: string): boolean {
  return host === 'localhost' || host === '127.0.0.1' || SocketAddress.parse(`[${host}]`)?.address === '::1';
}

/** Forwards the first port of the default range which no other session or service uses. */
async function reserveSystemPort(adb: ADB, host: string): Promise<number> {
  const [startPort, endPort] = SYSTEM_PORT_RANGE;
  let lastError: unknown;
  for (let port = startPort; port <= endPort; port++) {
    // adb may bind one loopback address family while another service owns the address the driver uses
    if (isLoopbackHost(host) && (await net.checkPortStatus(port, {host})) === 'open') {
      continue;
    }
    try {
      await adb.adbExec(['forward', '--no-rebind', `tcp:${port}`, `tcp:${DEVICE_PORT}`]);
      return port;
    } catch (error: unknown) {
      if (!PORT_UNAVAILABLE.test(String(error))) {
        throw error;
      }
      lastError = error;
    }
  }
  throw new Error(
    `Cannot find any free port in range ${startPort}..${endPort} on the ADB host. ` +
      `If terminated sessions have left their forwards there, find them with 'adb forward --list' ` +
      `and remove them with 'adb -s <udid> forward --remove tcp:<port>'`,
    {cause: lastError},
  );
}

import type {DefaultCreateSessionResult, ExternalDriver, InitialOpts, RouteMatcher, StringRecord} from '@appium/types';
import {DEFAULT_ADB_PORT} from 'appium-adb';
import {AndroidDriver} from 'appium-android-driver';
import {errors, isErrorType, DeviceSettings} from 'appium/driver.js';
import {net} from 'appium/support.js';
import {retryInterval} from 'asyncbox';

import {bidiEventMap} from './bidi-event-map.js';
import * as actionsCmds from './commands/actions.js';
import * as appInstallCmds from './commands/app-install.js';
import * as appManagementCmds from './commands/app-management.js';
import * as clipboardCmds from './commands/clipboard.js';
import * as contextCmds from './commands/context.js';
import * as elementCmds from './commands/element.js';
import * as idlingResourcesCmds from './commands/idling-resources.js';
import * as miscCmds from './commands/misc.js';
import * as orientationCmds from './commands/orientation.js';
import * as screenshotCmds from './commands/screenshot.js';
import {SYSTEM_PORT_RANGE} from './commands/server/constants.js';
import type {EspressoRunner} from './commands/server/runner.js';
import * as serverCmds from './commands/server/startup.js';
import * as servicesCmds from './commands/services.js';
import type {EspressoConstraints} from './constraints.js';
import {ESPRESSO_CONSTRAINTS} from './constraints.js';
import {DeviceClaim} from './device-claim.js';
import {executeMethodMap} from './execute-method-map.js';
import {newMethodMap} from './method-map.js';
import type {EspressoDriverCaps, EspressoDriverOpts, W3CEspressoDriverCaps} from './types.js';
import {isEmptyValue} from './utils/index.js';

// NO_PROXY contains the paths that we never want to proxy to espresso server.
// TODO:  Add the list of paths that we never want to proxy to espresso server.
// TODO: Need to segregate the paths better way using regular expressions wherever applicable.
// (Not segregating right away because more paths to be added in the NO_PROXY list)
const NO_PROXY: RouteMatcher[] = [
  ['GET', new RegExp('^/session/(?!.*/)')],
  ['GET', new RegExp('^/session/[^/]+/appium/capabilities')],
  ['GET', new RegExp('^/session/[^/]+/appium/commands')],
  ['GET', new RegExp('^/session/[^/]+/appium/context')],
  ['GET', new RegExp('^/session/[^/]+/appium/contexts')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/current_activity')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/current_package')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/display_density')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/is_keyboard_shown')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/orientation')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/rotation')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/system_bars')],
  ['GET', new RegExp('^/session/[^/]+/appium/device/system_time')],
  ['GET', new RegExp('^/session/[^/]+/appium/extensions')],
  ['GET', new RegExp('^/session/[^/]+/appium/settings')],
  ['GET', new RegExp('^/session/[^/]+/context')],
  ['GET', new RegExp('^/session/[^/]+/contexts')],
  ['GET', new RegExp('^/session/[^/]+/ime/[^/]+')],
  ['GET', new RegExp('^/session/[^/]+/network_connection')],
  ['GET', new RegExp('^/session/[^/]+/timeouts')],
  ['GET', new RegExp('^/session/[^/]+/url')],
  ['POST', new RegExp('^/session/[^/]+/appium/app/background')],
  ['POST', new RegExp('^/session/[^/]+/appium/app/close')],
  ['POST', new RegExp('^/session/[^/]+/appium/app/launch')],
  ['POST', new RegExp('^/session/[^/]+/appium/app/reset')],
  ['POST', new RegExp('^/session/[^/]+/appium/app/strings')],
  ['POST', new RegExp('^/session/[^/]+/appium/compare_images')],
  ['POST', new RegExp('^/session/[^/]+/appium/context')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/activate_app')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/app_installed')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/app_state')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/finger_print')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/get_clipboard')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/install_app')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/is_locked')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/lock')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/orientation')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/pull_file')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/pull_folder')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/push_file')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/remove_app')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/rotation')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/start_activity')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/terminate_app')],
  ['POST', new RegExp('^/session/[^/]+/appium/device/unlock')],
  ['POST', new RegExp('^/session/[^/]+/appium/getPerformanceData')],
  ['POST', new RegExp('^/session/[^/]+/appium/performanceData/types')],
  ['POST', new RegExp('^/session/[^/]+/appium/settings')],
  ['POST', new RegExp('^/session/[^/]+/appium/execute_driver')],
  ['POST', new RegExp('^/session/[^/]+/appium/start_recording_screen')],
  ['POST', new RegExp('^/session/[^/]+/appium/stop_recording_screen')],
  ['POST', new RegExp('^/session/[^/]+/context')],
  ['POST', new RegExp('^/session/[^/]+/execute')],
  ['POST', new RegExp('^/session/[^/]+/execute/async')],
  ['POST', new RegExp('^/session/[^/]+/execute/sync')],
  ['POST', new RegExp('^/session/[^/]+/execute_async')],
  ['POST', new RegExp('^/session/[^/]+/ime/[^/]+')],
  ['POST', new RegExp('^/session/[^/]+/location')],
  ['POST', new RegExp('^/session/[^/]+/network_connection')],
  ['POST', new RegExp('^/session/[^/]+/timeouts')],
  ['POST', new RegExp('^/session/[^/]+/url')],

  // MJSONWP commands
  ['GET', new RegExp('^/session/[^/]+/log/types')],
  ['POST', new RegExp('^/session/[^/]+/log')],

  // W3C commands
  // For Selenium v4 (W3C does not have this route)
  ['GET', new RegExp('^/session/[^/]+/se/log/types')],
  // For Selenium v4 (W3C does not have this route)
  ['POST', new RegExp('^/session/[^/]+/se/log')],
];

// This is a set of methods and paths that we never want to proxy to Chromedriver.
const CHROME_NO_PROXY: RouteMatcher[] = [
  ['GET', new RegExp('^/session/[^/]+/appium')],
  ['GET', new RegExp('^/session/[^/]+/context')],
  ['GET', new RegExp('^/session/[^/]+/element/[^/]+/rect')],
  ['GET', new RegExp('^/session/[^/]+/orientation')],
  ['POST', new RegExp('^/session/[^/]+/appium')],
  ['POST', new RegExp('^/session/[^/]+/context')],
  ['POST', new RegExp('^/session/[^/]+/orientation')],
  ['POST', new RegExp('^/session/[^/]+/touch/multi/perform')],
  ['POST', new RegExp('^/session/[^/]+/touch/perform')],

  // this is needed to make the mobile: commands working in web context
  ['POST', new RegExp('^/session/[^/]+/execute$')],
  ['POST', new RegExp('^/session/[^/]+/execute/sync')],

  // MJSONWP commands
  ['GET', new RegExp('^/session/[^/]+/log/types')],
  ['POST', new RegExp('^/session/[^/]+/log')],

  // W3C commands
  // For Selenium v4 (W3C does not have this route)
  ['GET', new RegExp('^/session/[^/]+/se/log/types')],
  // For Selenium v4 (W3C does not have this route)
  ['POST', new RegExp('^/session/[^/]+/se/log')],
];

const LOCATOR_STRATEGIES_ESPRESSO_CONTEXT = [
  'id',
  'class name',
  'accessibility id',
  'text',
  '-android viewtag',
  'tag name',
  '-android datamatcher',
  '-android viewmatcher',
  'xpath',
];
const LOCATOR_STRATEGIES_COMPOSE_CONTEXT = [
  'accessibility id',
  'text',
  '-android viewtag',
  'tag name',
  'link text',
  'xpath',
];

export class EspressoDriver
  extends AndroidDriver<EspressoConstraints>
  implements ExternalDriver<EspressoConstraints, string, StringRecord>
{
  static override newMethodMap = newMethodMap;
  static override newBidiEvents = bidiEventMap;
  static override executeMethodMap = executeMethodMap as unknown as typeof AndroidDriver.executeMethodMap;

  _originalIme: string | null;

  espresso!: EspressoRunner;

  wasAnimationEnabled?: boolean;

  override caps: EspressoDriverCaps;

  override opts: EspressoDriverOpts;

  override desiredCapConstraints: EspressoConstraints;

  private deviceClaim?: DeviceClaim;
  private deletion?: Promise<void>;

  constructor(opts: InitialOpts = {} as InitialOpts, shouldValidateCaps = true) {
    // `shell` overwrites adb.shell, so remove
    if ('shell' in opts) {
      delete (opts as {shell?: unknown}).shell;
    }

    super(opts, shouldValidateCaps);
    this.locatorStrategies = LOCATOR_STRATEGIES_ESPRESSO_CONTEXT;
    this.desiredCapConstraints = ESPRESSO_CONSTRAINTS;
    this.jwpProxyAvoid = NO_PROXY;
    this._originalIme = null;

    this.caps = {} as EspressoDriverCaps;
    this.opts = opts as EspressoDriverOpts;
    this.settings = new DeviceSettings({}, this.onSettingsUpdate.bind(this));

    this.chromedriver = undefined;
  }

  get appOnDevice(): boolean {
    return appInstallCmds.isAppOnDevice(this);
  }

  override async createSession(
    w3cCapabilities: W3CEspressoDriverCaps,
  ): Promise<DefaultCreateSessionResult<EspressoConstraints>> {
    this.deletion = undefined;
    try {
      const [sessionId, caps] = await super.createSession(w3cCapabilities);

      const serverDetails = {
        platform: 'LINUX',
        webStorageEnabled: false,
        takesScreenshot: true,
        javascriptEnabled: true,
        databaseEnabled: false,
        networkConnectionEnabled: true,
        locationContextEnabled: false,
        warnings: {},
        desired: Object.assign({}, this.caps),
      };

      this.caps = Object.assign(serverDetails, this.caps);

      this.curContext = this.defaultContextName();

      const defaultOpts = {
        fullReset: false,
        autoLaunch: true,
        adbPort: DEFAULT_ADB_PORT,
        androidInstallTimeout: 90000,
      };
      this.opts = Object.assign({}, defaultOpts, this.opts);

      if (this.isChromeSession) {
        if (this.opts.app) {
          this.log.warn(`'browserName' capability will be ignored`);
          this.log.warn(
            `Chrome browser cannot be run in Espresso sessions because Espresso automation doesn't ` +
              `have permission to access Chrome`,
          );
        } else {
          throw this.log.errorWithException(
            `Chrome browser sessions cannot be run in Espresso because Espresso ` +
              `automation doesn't have permission to access Chrome`,
          );
        }
      }

      this.opts.adbPort = this.opts.adbPort || DEFAULT_ADB_PORT;
      // get device udid for this session
      const {udid, emPort} = await this.getDeviceInfoFromCaps();
      this.opts.udid = udid;
      (this.opts as EspressoDriverOpts & {emPort: typeof emPort}).emPort = emPort;
      const claim = new DeviceClaim(
        udid,
        this.getAdbHost(),
        this.opts.adbPort,
        (err) => this.startUnexpectedShutdown(err),
        (message) => this.log.warn(message),
      );
      this.deviceClaim = claim;
      appInstallCmds.validateResetOptions(this);
      // now that we know our java version and device info, we can create our
      // ADB instance
      this.adb = await this.createADB();

      if (this.opts.app) {
        // find and copy, or download and unzip an app url or path
        this.opts.app = await this.helpers.configureApp(this.opts.app, {
          onPostProcess: this.onPostConfigureApp.bind(this),
          supportedExtensions: appInstallCmds.SUPPORTED_EXTENSIONS,
        });
      } else if (this.appOnDevice) {
        // the app isn't an actual app file but rather something we want to
        // assume is on the device and just launch via the appPackage
        this.log.info(
          `App file was not listed, instead we're going to run ${this.opts.appPackage} directly on the device`,
        );
        if (!(await this.adb.isAppInstalled(this.opts.appPackage as string))) {
          throw this.log.errorWithException(
            `Could not find the package '${this.opts.appPackage}' installed on the device`,
          );
        }
      }

      await claim.start(async () => {
        this.opts.systemPort = this.opts.systemPort || (await net.getFreePort({port: SYSTEM_PORT_RANGE}));
        await this.startEspressoSession();
      });
      return [sessionId, caps];
    } catch (e: unknown) {
      await this.deleteSession();
      const cause = e instanceof Error ? e : new Error(String(e));
      cause.message +=
        `${cause.message.endsWith('.') ? '' : '.'} Check ` +
        'https://appium.github.io/appium-espresso-driver/latest/troubleshooting/startup/ ' +
        'regarding advanced session startup troubleshooting.';
      if (isErrorType(e, errors.SessionNotCreatedError)) {
        throw e;
      }
      throw new errors.SessionNotCreatedError(cause.message, cause as Error);
    }
  }

  override async deleteSession(): Promise<void> {
    return (this.deletion ??= this.releaseSession());
  }

  /**
   * Turn on or off animation scale.
   * '--no-window-animation' instrument argument for Espresso disables window animations,
   * but it does not bring the animation scale back to the pre-instrument process start state in Espresso
   * unlike Appium UIA2 driver case. We want to disable/enable the animation scale only in an appium espresso session as possible.
   * @param isEnabled
   */
  async setWindowAnimationState(isEnabled: boolean): Promise<void> {
    const isAnimationOn = await this.adb.isAnimationOn();
    const shouldDisableAnimation = !isEnabled && isAnimationOn;
    const shouldEnableAnimation = isEnabled && !isAnimationOn;

    if (shouldDisableAnimation) {
      this.log.debug(
        'Disabling window animation as "disableWindowAnimation" capability is set to true/fallback to default value "true"',
      );
      await this.settingsApp.setAnimationState(false);
      this.wasAnimationEnabled = true;
    } else if (shouldEnableAnimation) {
      this.log.debug('Enabling window animation as "disableWindowAnimation" capability is set to false');
      await this.settingsApp.setAnimationState(true);
      this.wasAnimationEnabled = false;
    } else {
      this.log.debug(`Window animation is already ${isEnabled ? 'enabled' : 'disabled'}`);
    }
  }

  async initWebview(): Promise<void> {
    const viewName = this.defaultWebviewName();
    const timeout = this.opts.autoWebviewTimeout || 2000;
    this.log.info(`Setting webview to context '${viewName}' with timeout ${timeout}ms`);
    await retryInterval(timeout / 500, 500, this.setContext.bind(this), viewName);
  }

  async addDeviceInfoToCaps(): Promise<void> {
    const {apiVersion, platformVersion, manufacturer, model, realDisplaySize, displayDensity} =
      await this.mobileGetDeviceInfo();
    this.caps.deviceApiLevel = parseInt(apiVersion, 10);
    this.caps.platformVersion = platformVersion;
    this.caps.deviceScreenSize = realDisplaySize;
    this.caps.deviceScreenDensity = displayDensity;
    this.caps.deviceModel = model;
    this.caps.deviceManufacturer = manufacturer;
  }

  async onSettingsUpdate(key: string, value: unknown): Promise<void> {
    if (key === 'driver') {
      this.locatorStrategies =
        String(value).toLowerCase() === 'compose'
          ? LOCATOR_STRATEGIES_COMPOSE_CONTEXT
          : LOCATOR_STRATEGIES_ESPRESSO_CONTEXT;
    }
  }

  override proxyActive(sessionId?: string | null): boolean {
    void sessionId;
    // we always have an active proxy to the espresso server
    return true;
  }

  override canProxy(sessionId?: string | null): boolean {
    void sessionId;
    // we can always proxy to the espresso server
    return true;
  }

  override getProxyAvoidList(sessionId?: string | null): RouteMatcher[] {
    void sessionId;
    // we are maintaining two sets of NO_PROXY lists, one for chromedriver(CHROME_NO_PROXY)
    // and one for Espresso(NO_PROXY), based on current context will return related NO_PROXY list
    this.jwpProxyAvoid = this.chromedriver == null ? NO_PROXY : CHROME_NO_PROXY;
    if (this.opts.nativeWebScreenshot) {
      this.jwpProxyAvoid = [...this.jwpProxyAvoid, ['GET', new RegExp('^/session/[^/]+/screenshot')]];
    }

    return this.jwpProxyAvoid;
  }

  private async releaseSession(): Promise<void> {
    const claim = this.deviceClaim;
    try {
      if (claim && !claim.beginTeardown()) {
        return await super.deleteSession();
      }
      try {
        await this.teardownSession();
      } finally {
        try {
          await super.deleteSession();
        } finally {
          await serverCmds.removePortForward(this);
        }
      }
    } finally {
      claim?.release();
      this.deviceClaim = undefined;
    }
  }

  private async teardownSession(): Promise<void> {
    this.log.debug('Deleting espresso session');

    // The screenrecord based recording is discarded by the parent class
    const screenRecordingStopTasks = [
      async () => {
        const isSupported = (await this.adb.getApiLevel()) >= 29;
        if (isSupported && (await this.mobileIsMediaProjectionRecordingRunning())) {
          // The video stays on the device until the next recording starts, there is no need to pull it here
          if (await this.settingsApp.makeMediaProjectionRecorder().stop()) {
            this.log.info('The media projection recording has been stopped');
          }
        }
      },
      async () => {
        if (!isEmptyValue(this._screenStreamingProps)) {
          await this.mobileStopScreenStreaming();
        }
      },
    ];

    if (this.espresso && Object.keys(this.sessionChromedrivers).length) {
      await this.stopChromedriverProxies();
    }
    await serverCmds.teardown(this);

    if (this.adb) {
      // A failed recorder must not prevent device settings from being restored.
      for (const result of await Promise.allSettled(screenRecordingStopTasks.map((stop) => stop()))) {
        if (result.status === 'rejected') {
          const {reason} = result;
          const message = reason instanceof Error ? reason.message : String(reason);
          this.log.warn(`Unable to stop a recording or stream: ${message}`);
        }
      }
      if (this.wasAnimationEnabled) {
        try {
          await this.settingsApp.setAnimationState(true);
        } catch (err: unknown) {
          const message = err instanceof Error ? err.message : String(err);
          this.log.warn(`Unable to reset animation: ${message}`);
        }
      }
      if (this._originalIme) {
        try {
          await this.adb.setIME(this._originalIme);
        } catch (e: unknown) {
          const message = e instanceof Error ? e.message : String(e);
          this.log.warn(`Cannot restore the original IME: ${message}`);
        }
      }
      if (!this.isChromeSession && this.opts.appPackage && !this.opts.dontStopAppOnReset) {
        await this.adb.forceStop(this.opts.appPackage);
      }
      if (this.opts.fullReset && !this.opts.skipUninstall && !this.appOnDevice) {
        this.log.debug(`FULL_RESET set to 'true', Uninstalling '${this.opts.appPackage}'`);
        await this.adb.uninstallApk(this.opts.appPackage as string);
      }
      if ((await this.adb.getApiLevel()) >= 28) {
        // Android P
        this.log.info('Restoring hidden api policy to the device default configuration');
        await this.adb.setDefaultHiddenApiPolicy(!!this.opts.ignoreHiddenApiPolicyError);
      }
    }
  }
}

Object.assign(EspressoDriver.prototype, {
  // actions
  performActions: actionsCmds.performActions,

  // app-install
  unzipApp: appInstallCmds.unzipApp,
  onPostConfigureApp: appInstallCmds.onPostConfigureApp,
  initAUT: appInstallCmds.initAUT,

  // app-management
  startActivity: appManagementCmds.startActivity,
  mobileStartActivity: appManagementCmds.mobileStartActivity,

  // clipboard
  getClipboard: clipboardCmds.getClipboard,
  mobileGetClipboard: clipboardCmds.getClipboard,
  mobileSetClipboard: clipboardCmds.mobileSetClipboard,

  // context
  mobileWebAtoms: contextCmds.mobileWebAtoms,
  suspendChromedriverProxy: contextCmds.suspendChromedriverProxy,

  // element
  mobileType: elementCmds.mobileType,
  mobilePerformEditorAction: elementCmds.mobilePerformEditorAction,
  mobileSwipe: elementCmds.mobileSwipe,
  mobileOpenDrawer: elementCmds.mobileOpenDrawer,
  mobileCloseDrawer: elementCmds.mobileCloseDrawer,
  mobileSetDate: elementCmds.mobileSetDate,
  mobileSetTime: elementCmds.mobileSetTime,
  mobileNavigateTo: elementCmds.mobileNavigateTo,
  mobileScrollToPage: elementCmds.mobileScrollToPage,
  mobileFlashElement: elementCmds.mobileFlashElement,
  mobileClickAction: elementCmds.mobileClickAction,
  mobileDismissAutofill: elementCmds.mobileDismissAutofill,

  // idling-resources
  mobileRegisterIdlingResources: idlingResourcesCmds.mobileRegisterIdlingResources,
  mobileUnregisterIdlingResources: idlingResourcesCmds.mobileUnregisterIdlingResources,
  mobileListIdlingResources: idlingResourcesCmds.mobileListIdlingResources,
  mobileWaitForUIThread: idlingResourcesCmds.mobileWaitForUIThread,

  // misc
  mobilePressKey: miscCmds.mobilePressKey,
  mobileGetDeviceInfo: miscCmds.mobileGetDeviceInfo,
  mobileShake: miscCmds.mobileShake,
  mobileIsToastVisible: miscCmds.mobileIsToastVisible,
  getDisplayDensity: miscCmds.getDisplayDensity,
  mobileBackdoor: miscCmds.mobileBackdoor,
  mobileUiautomator: miscCmds.mobileUiautomator,
  mobileUiautomatorPageSource: miscCmds.mobileUiautomatorPageSource,
  updateSettings: miscCmds.updateSettings,
  getSettings: miscCmds.getSettings,

  // orientation
  getOrientation: orientationCmds.getOrientation,
  setOrientation: orientationCmds.setOrientation,
  getRotation: orientationCmds.getRotation,
  setRotation: orientationCmds.setRotation,

  // screenshot
  getScreenshot: screenshotCmds.getScreenshot,
  mobileScreenshots: screenshotCmds.mobileScreenshots,

  // server
  startEspressoSession: serverCmds.startSession,
  initEspressoServer: serverCmds.initServer,

  // services
  mobileStartService: servicesCmds.mobileStartService,
  mobileStopService: servicesCmds.mobileStopService,
});

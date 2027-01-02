// Android's settings service and the Settings activity can stay unavailable for
// several seconds after WebdriverIO exhausts its own session creation retries.
const SETTINGS_RETRY_DELAY_MS = 10_000;

/** Return the delay before the single retry, or null to propagate the failure. */
export function getStartupRetryDelay(message: string): number | null {
  if (
    /Can't find service: settings(?:\s|$)/.test(message) ||
    message.includes('Activity class {io.appium.settings/io.appium.settings.Settings} does not exist')
  ) {
    return SETTINGS_RETRY_DELAY_MS;
  }
  if (message.includes('Appium Settings app is not running') || message.includes('DeadSystemException')) {
    return 0;
  }
  return null;
}

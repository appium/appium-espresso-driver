import type {AppiumLogger} from '@appium/types';

import type {EspressoDriverOpts} from './types.js';

type ValidationLogger = Pick<AppiumLogger, 'warn' | 'errorWithException'>;

/**
 * Checks the capabilities of a Chrome session. Espresso cannot automate Chrome,
 * so `browserName` is ignored if `app` is set and rejected otherwise.
 */
export function validateChromeSession(opts: Partial<Pick<EspressoDriverOpts, 'app'>>, log: ValidationLogger): void {
  if (!opts.app) {
    throw log.errorWithException(
      `Chrome browser sessions cannot be run in Espresso because Espresso ` +
        `automation doesn't have permission to access Chrome`,
    );
  }
  log.warn(`'browserName' capability will be ignored`);
  log.warn(
    `Chrome browser cannot be run in Espresso sessions because Espresso automation doesn't ` +
      `have permission to access Chrome`,
  );
}

/** Checks that `fullReset` comes with an `app` to reinstall. */
export function validateResetOptions(
  opts: Partial<Pick<EspressoDriverOpts, 'app' | 'fullReset'>>,
  log: ValidationLogger,
): void {
  if (opts.fullReset && !opts.app) {
    throw log.errorWithException('Full reset requires an app capability, use fastReset if app is not provided');
  }
}

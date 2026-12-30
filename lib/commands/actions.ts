import type {StringRecord} from '@appium/types';
import {errors} from 'appium/driver.js';

import type {EspressoDriver} from '../driver.js';

/**
 * Performs a sequence of W3C actions (e.g., pointer, key, wheel actions).
 * @param actions - Array of action objects following the W3C Actions protocol
 * @returns Promise that resolves when all actions are performed
 */
export async function performActions(this: EspressoDriver, actions: StringRecord[]): Promise<void> {
  this.log.debug(`Received the following W3C actions: ${JSON.stringify(actions, null, '  ')}`);
  if (!Array.isArray(actions)) {
    throw new errors.InvalidArgumentError('Expected an array of input sources');
  }
  await this.espresso.jwproxy.command('/actions', 'POST', {actions});
}

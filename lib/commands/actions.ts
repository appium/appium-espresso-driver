import type {StringRecord} from '@appium/types';
import {errors} from 'appium/driver.js';

import type {EspressoDriver} from '../driver.js';

/**
 * Performs a sequence of W3C actions (e.g., pointer, key, wheel actions).
 * @param actions - Array of action objects following the W3C Actions protocol
 * @returns Promise that resolves when all actions are performed
 */
export async function performActions(this: EspressoDriver, actions: StringRecord[]): Promise<void> {
  if (!Array.isArray(actions)) {
    throw new errors.InvalidArgumentError('Expected an array of input sources');
  }
  // Some clients default to mouse for finger gestures. Only an explicit pen opts into stylus input.
  const normalizedActions = actions.map((action) =>
    action?.type === 'pointer' && action.parameters?.pointerType !== 'pen'
      ? {...action, parameters: {pointerType: 'touch'}}
      : action,
  );
  await this.espresso.jwproxy.command('/actions', 'POST', {actions: normalizedActions});
}

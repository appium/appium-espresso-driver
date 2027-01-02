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
  const normalizedActions = actions.map((action) => {
    if (action?.type !== 'pointer') {
      return action;
    }
    // Some clients send mouse for finger gestures. Preserve that behavior unless the session opts in.
    if (!this.opts.useNativePointerTypes) {
      return {...action, parameters: {pointerType: 'touch'}};
    }
    const {parameters = {}} = action;
    if (!parameters || typeof parameters !== 'object' || Array.isArray(parameters)) {
      throw new errors.InvalidArgumentError('Pointer parameters must be an object');
    }
    const {pointerType = 'touch'} = parameters;
    if (!['touch', 'mouse', 'pen'].includes(pointerType)) {
      throw new errors.InvalidArgumentError('pointerType must be touch, mouse or pen');
    }
    return {...action, parameters: {...parameters, pointerType}};
  });
  await this.espresso.jwproxy.command('/actions', 'POST', {actions: normalizedActions});
}

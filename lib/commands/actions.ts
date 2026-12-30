import type {StringRecord} from '@appium/types';
import {errors} from 'appium/driver.js';

import type {EspressoDriver} from '../driver.js';

/**
 * Performs a sequence of W3C actions (e.g., pointer, key, wheel actions).
 * Automatically converts pointer actions to touch type for mobile compatibility.
 * @param actions - Array of action objects following the W3C Actions protocol
 * @returns Promise that resolves when all actions are performed
 */
export async function performActions(this: EspressoDriver, actions: StringRecord[]): Promise<void> {
  this.log.debug(`Received the following W3C actions: ${JSON.stringify(actions, null, '  ')}`);
  if (!Array.isArray(actions)) {
    throw new errors.InvalidArgumentError('Expected an array of input sources');
  }
  const preprocessedActions = actions.map((action) => {
    if (!action || typeof action !== 'object' || Array.isArray(action)) {
      throw new errors.InvalidArgumentError('Expected an input source object');
    }
    if (action.type !== 'pointer') {
      return action;
    }
    const {parameters = {}} = action;
    if (
      !parameters ||
      typeof parameters !== 'object' ||
      Array.isArray(parameters) ||
      ('pointerType' in parameters && !['mouse', 'pen', 'touch'].includes(parameters.pointerType))
    ) {
      throw new errors.InvalidArgumentError(
        'Expected pointer parameters with an optional mouse, pen or touch pointerType',
      );
    }
    // Selenium defaults to mouse. Normalize only after checking the original parameters.
    return {...action, parameters: {pointerType: 'touch'}};
  });
  this.log.debug(`Preprocessed actions: ${JSON.stringify(preprocessedActions, null, '  ')}`);
  await this.espresso.jwproxy.command('/actions', 'POST', {actions: preprocessedActions});
}

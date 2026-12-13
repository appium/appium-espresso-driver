import {fileURLToPath} from 'node:url';

import {node} from 'appium/support.js';

const MODULE_NAME = 'appium-espresso-driver';

/**
 * Returns the root folder of the appium-espresso-driver module.
 *
 * @throws {Error} If the root folder cannot be found
 */
export function getPackageRoot(): string {
  const root = node.getModuleRootSync(MODULE_NAME, fileURLToPath(import.meta.url));
  if (!root) {
    throw new Error(`Cannot find the root folder of the ${MODULE_NAME} module`);
  }
  return root;
}

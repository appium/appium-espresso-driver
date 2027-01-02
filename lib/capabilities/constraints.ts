import type {Constraints} from '@appium/types';
import {commonCapConstraints} from 'appium-android-driver';

export const ESPRESSO_CONSTRAINTS = {
  ...commonCapConstraints,
  useNativePointerTypes: {
    isBoolean: true,
  },
  systemPort: {
    isNumber: true,
  },
  launchTimeout: {
    isNumber: true,
  },
  forceEspressoRebuild: {
    isBoolean: true,
  },
  espressoServerLaunchTimeout: {
    isNumber: true,
  },
  espressoBuildConfig: {
    isString: true,
  },
  showGradleLog: {
    isBoolean: true,
  },
  skipServerInstallation: {
    isBoolean: true,
  },
  intentOptions: {
    isObject: true,
  },
  disableSuppressAccessibilityService: {
    isBoolean: true,
  },
  activityOptions: {
    isObject: true,
  },
  appLocale: {
    isObject: true,
  },
  autoLaunch: {
    isBoolean: true,
  },
} as const satisfies Constraints;

export type EspressoConstraints = typeof ESPRESSO_CONSTRAINTS;

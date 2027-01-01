export interface DeviceInfo {
  apiVersion: string;
  platformVersion: string;
  manufacturer: string;
  model: string;
  realDisplaySize: string;
  displayDensity: number;
}

/**
 * A dictionary where each key contains a unique display identifier
 * and values are dictionaries with following items:
 * - id: Display identifier
 * - name: Display name, could be empty
 * - isDefault: Whether this display is the default one
 * - payload: The actual PNG screenshot data encoded to base64 string
 */
export interface ScreenshotsInfo {
  [displayId: string]: {
    id: string;
    /** Not set if the display reports no identification data (EDID) */
    name?: string;
    isDefault: boolean;
    payload: string;
  };
}

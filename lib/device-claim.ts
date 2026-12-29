import {errors} from 'appium/driver.js';
import {withTimeout} from 'asyncbox';

const RELEASE_TIMEOUT_MS = 15000;
const claimsByDevice = new Map<string, Set<DeviceClaim>>();

/**
 * Coordinates Espresso sessions in this driver process. All host ports for a device
 * reach the same instrumentation server, so a new startup must wait for cleanup.
 */
export class DeviceClaim {
  private readonly released = Promise.withResolvers<void>();
  private readonly replaced = Promise.withResolvers<void>();
  private phase: 'waiting' | 'starting' | 'active' | 'releasing' = 'waiting';
  private replacementError?: Error;
  private shutdown?: Promise<void>;
  private readonly key: string;

  constructor(
    private readonly udid: string,
    host: string | undefined,
    port: number,
    private readonly stopActiveSession: (error: Error) => Promise<void>,
  ) {
    const adbHost = host?.toLowerCase() || 'localhost';
    this.key = JSON.stringify([adbHost === '127.0.0.1' ? 'localhost' : adbHost, port, udid]);
  }

  /** Register before yielding. A third request must still see the owner if it replaces a waiter. */
  async waitForDevice(timeoutMs = RELEASE_TIMEOUT_MS): Promise<void> {
    const claims = claimsByDevice.get(this.key) ?? new Set<DeviceClaim>();
    const previous = [...claims];
    claims.add(this);
    claimsByDevice.set(this.key, claims);

    if (previous.length) {
      const pending = previous.map((claim) => claim.replace());
      await withTimeout(
        Promise.race([Promise.all(pending), this.replaced.promise]),
        timeoutMs,
        new errors.SessionNotCreatedError(
          `Timed out after ${timeoutMs}ms waiting for device '${this.udid}' to be released`,
        ),
      );
    }
  }

  /** Check again after the await in createSession, even if there was no previous owner. */
  beginSetup(): void {
    this.throwIfReplaced();
    this.phase = 'starting';
  }

  /** Only a fully started session can be shut down from another request. */
  activate(): void {
    this.throwIfReplaced();
    this.phase = 'active';
  }

  /** A waiting request has no device resources to clean up. */
  beginTeardown(): boolean {
    const ownsDevice = this.phase !== 'waiting';
    this.phase = 'releasing';
    return ownsDevice;
  }

  /** Wake all waiters only once the driver has finished cleanup. */
  release(): void {
    const claims = claimsByDevice.get(this.key);
    claims?.delete(this);
    if (!claims?.size) {
      claimsByDevice.delete(this.key);
    }
    this.released.resolve();
  }

  private async replace(): Promise<void> {
    if (this.phase === 'releasing' || this.replacementError) {
      return this.released.promise;
    }
    const message = `This session was replaced by a newer one on device '${this.udid}'`;
    if (this.phase === 'active') {
      // A shutdown listener can fail before deleteSession begins. Let a later request retry.
      this.shutdown ??= this.stopActiveSession(new errors.NoSuchDriverError(message));
      try {
        await this.shutdown;
      } catch (err) {
        this.shutdown = undefined;
        throw err;
      }
      return;
    }
    this.replacementError = new errors.SessionNotCreatedError(message);
    this.replaced.resolve();
    return this.released.promise;
  }

  private throwIfReplaced(): void {
    if (this.replacementError) {
      throw this.replacementError;
    }
  }
}

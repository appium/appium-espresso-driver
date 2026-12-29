import {setImmediate as nextTurn} from 'node:timers/promises';

import {errors} from 'appium/driver.js';
import {AsyncLock, LockTimeoutError, withTimeout} from 'asyncbox';

const DEFAULT_DEVICE_CLAIM_TIMEOUT_MS = 120000;
const MAX_TIMER_MS = 2 ** 31 - 1;

const startups = new AsyncLock();
const owners = new Map<string, DeviceClaim>();

/** Host ports on one ADB device share an instrumentation server. */
export class DeviceClaim {
  private readonly released = Promise.withResolvers<void>();
  private releasing = false;
  private readonly key: string;

  constructor(
    private readonly udid: string,
    host: string | undefined,
    port: number,
    private readonly stopActiveSession: (error: Error) => Promise<void>,
    private readonly warn: (message: string) => void,
  ) {
    const adbHost = host?.toLowerCase() || 'localhost';
    this.key = JSON.stringify([adbHost === '127.0.0.1' ? 'localhost' : adbHost, port, udid]);
  }

  /** Queue only the startup. A later request can replace a fully started session. */
  async start(setup: () => Promise<void>, timeout = DEFAULT_DEVICE_CLAIM_TIMEOUT_MS): Promise<void> {
    if (!Number.isInteger(timeout) || timeout <= 0 || timeout > MAX_TIMER_MS) {
      throw new errors.InvalidArgumentError('appium:deviceClaimTimeout must be an integer from 1 to 2147483647 ms');
    }
    const deadline = performance.now() + timeout;
    const timedOut = new errors.SessionNotCreatedError(
      `Timed out after ${timeout}ms waiting for device '${this.udid}' to be released`,
    );
    const remaining = () => {
      const ms = Math.ceil(deadline - performance.now());
      if (ms <= 0) {
        throw timedOut;
      }
      return ms;
    };
    try {
      await startups.acquire(
        this.key,
        async () => {
          const previous = owners.get(this.key);
          if (previous) {
            // Let Appium register the session and attach its shutdown listener first.
            await nextTurn();
            const waitMs = remaining();
            await withTimeout(previous.stop(), waitMs, timedOut);
          }
          // Cleanup can finish after the deadline but before the timer callback runs.
          remaining();
          owners.set(this.key, this);
          await setup();
        },
        {timeout},
      );
    } catch (err) {
      if (err instanceof LockTimeoutError && owners.get(this.key) !== this) {
        throw timedOut;
      }
      throw err;
    }
  }

  /** Only the current owner may stop instrumentation or remove port forwards. */
  beginTeardown(): boolean {
    this.releasing = true;
    return owners.get(this.key) === this;
  }

  /** Wake waiters after host resources are cleaned up. */
  release(): void {
    if (owners.get(this.key) === this) {
      owners.delete(this.key);
    }
    this.released.resolve();
  }

  private async stop(): Promise<void> {
    if (!this.releasing) {
      try {
        await this.stopActiveSession(
          new errors.NoSuchDriverError(`This session was replaced by a newer one on device '${this.udid}'`),
        );
      } catch (err) {
        if (!this.releasing) {
          throw err;
        }
        this.warn(`Failed to tear down the previous session: ${err instanceof Error ? err.message : String(err)}`);
      }
    }
    await this.released.promise;
  }
}

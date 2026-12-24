import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('screenshot commands', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    command = sandbox.stub().resolves('ok');
    driver.espresso = {jwproxy: {command}} as any;
  });

  afterEach(function () {
    sandbox.restore();
  });

  describe('mobile: screenshots', function () {
    const DUMPSYS =
      'Display 4619827259835644672 (HWC display 0): port=0 pnpId=GGL displayName="EMU_display_0"\n' +
      'Display 4619827259835644673 (HWC display 1): port=1 pnpId=GGL displayName="EMU_display_1"\n';
    let shell: sinon.SinonStub;
    let takeScreenshot: sinon.SinonStub;

    async function screenshots(args: Record<string, any> = {}): Promise<any> {
      return await (driver as any).execute('mobile: screenshots', [args]);
    }

    beforeEach(function () {
      shell = sandbox.stub().resolves(DUMPSYS);
      takeScreenshot = sandbox.stub().callsFake(async (id: string) => Buffer.from(`png-${id}`));
      driver.adb = {shell, takeScreenshot} as any;
    });

    it('should take a screenshot of every display', async function () {
      assert.deepEqual(await screenshots(), {
        '4619827259835644672': {
          id: '4619827259835644672',
          isDefault: true,
          name: 'EMU_display_0',
          payload: Buffer.from('png-4619827259835644672').toString('base64'),
        },
        '4619827259835644673': {
          id: '4619827259835644673',
          isDefault: false,
          name: 'EMU_display_1',
          payload: Buffer.from('png-4619827259835644673').toString('base64'),
        },
      });
    });

    it('should take a screenshot of the requested display only', async function () {
      const res = await screenshots({displayId: '4619827259835644673'});
      assert.deepEqual(Object.keys(res), ['4619827259835644673']);
      assert.deepEqual(takeScreenshot.args, [['4619827259835644673']]);
    });

    // SurfaceFlinger prints port, pnpId and displayName only when the display reports a valid EDID.
    // Otherwise the line ends with the reason, as on a Pixel 2 with Android 11.
    it('should take a screenshot of a display that has no identification data', async function () {
      shell.resolves('Display 0 (HWC display 0): no identification data\n');
      assert.deepEqual(await screenshots(), {
        '0': {id: '0', isDefault: true, name: undefined, payload: Buffer.from('png-0').toString('base64')},
      });
    });

    it('should accept each wording used for missing or unusable identification data', async function () {
      shell.resolves(
        'Display 0 (HWC display 0): no display identification data\n' +
          'Display 1 (HWC display 1): empty display identification data\n' +
          'Display 2 (HWC display 2): unknown format for display identification data\n' +
          'Display 3 (HWC display 3): unknown identification data: 0 ff\n' +
          'Display 4 (HWC display 4): invalid EDID\n',
      );
      const res = await screenshots();
      assert.deepEqual(Object.keys(res), ['0', '1', '2', '3', '4']);
      assert.deepEqual(
        Object.values<any>(res).map(({isDefault, name}) => [isDefault, name]),
        [[true, undefined], ...Array(4).fill([false, undefined])],
      );
    });

    it('should not take the name of the next display for one without identification data', async function () {
      shell.resolves(
        'Display 0 (HWC display 0): no identification data\n' +
          'Display 4619827259835644673 (HWC display 1): port=1 pnpId=GGL displayName="EMU_display_1"\n',
      );
      const res = await screenshots();
      assert.equal(res['0'].name, undefined);
      assert.equal(res['4619827259835644673'].name, 'EMU_display_1');
    });

    it('should read the HWC display number and not a similar text in the display name', async function () {
      shell.resolves('Display 9 (HWC display 1): port=1 pnpId=ABC displayName="(display 0)"\n');
      assert.deepEqual(await screenshots(), {
        '9': {id: '9', isDefault: false, name: '(display 0)', payload: Buffer.from('png-9').toString('base64')},
      });
    });

    it('should reject an unknown display', async function () {
      await assert.rejects(screenshots({displayId: 1}), /is not known/);
      assert.equal(takeScreenshot.called, false);
    });

    it('should fail when no display can be parsed', async function () {
      shell.resolves('no displays');
      await assert.rejects(screenshots(), /Cannot determine/);
      assert.equal(takeScreenshot.called, false);
    });
  });

  it('should get the screenshot of the current screen from the server', async function () {
    command.resolves('aW1n');
    assert.equal(await driver.getScreenshot(), 'aW1n');
    assert.deepEqual(command.firstCall.args, ['/screenshot', 'GET']);
  });
});

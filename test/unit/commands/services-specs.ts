import assert from 'node:assert/strict';
import {describe, it, beforeEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

describe('services', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    command = sinon.stub().resolves('io.appium.test/.Service');
    driver.espresso = {jwproxy: {command}} as any;
  });

  describe('mobile: startService', function () {
    it('should pass foreground as foreground and user as user', async function () {
      assert.equal(
        await (driver as any).execute('mobile: startService', [
          {intent: 'io.appium.test/.Service', foreground: true, user: 10},
        ]),
        'io.appium.test/.Service',
      );
      assert.deepEqual(command.firstCall.args, [
        '/appium/execute_mobile/start_service',
        'POST',
        {intent: 'io.appium.test/.Service', foreground: true, user: 10},
      ]);
    });

    it('should keep foreground when no user is given', async function () {
      await (driver as any).execute('mobile: startService', [{intent: 'io.appium.test/.Service', foreground: true}]);
      assert.equal(command.firstCall.args[2].foreground, true);
    });
  });
});

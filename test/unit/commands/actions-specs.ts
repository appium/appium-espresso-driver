import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('actions commands', function () {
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

  it('preserves pointer types and wheel deltas for native dispatch', async function () {
    // Selenium sends an explicit mouse pointer type by default
    const pointer = {
      type: 'pointer',
      id: 'finger',
      parameters: {pointerType: 'mouse'},
      actions: [{type: 'pointerDown', button: 0}],
    };
    const key = {type: 'key', id: 'kb', actions: [{type: 'keyDown', value: 'a'}]};
    const wheel = {type: 'wheel', id: 'wheel', actions: [{type: 'scroll', x: 0, y: 0, deltaX: 0, deltaY: 10}]};
    await driver.performActions([pointer, key, wheel]);
    assert.deepEqual(command.firstCall.args, ['/actions', 'POST', {actions: [pointer, key, wheel]}]);
  });

  it('passes pen properties and omitted parameters through unchanged', async function () {
    const actions = [
      {
        type: 'pointer',
        id: 'p',
        parameters: {pointerType: 'pen'},
        actions: [{type: 'pointerDown', button: 0, tiltX: 20}],
      },
      {type: 'pointer', id: 'm', actions: []},
    ];
    await driver.performActions(actions);
    assert.deepEqual(command.firstCall.args, ['/actions', 'POST', {actions}]);
  });
});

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

  it('routes only native POST /actions through the driver', function () {
    const route = '/session/example/actions';
    assert.equal(driver.proxyRouteIsAvoided('example', 'POST', route), true);
    assert.equal(driver.proxyRouteIsAvoided('example', 'POST', route + '?test=1'), true);
    assert.equal(driver.proxyRouteIsAvoided('example', 'DELETE', route), false);
    driver.chromedriver = {} as any;
    assert.equal(driver.proxyRouteIsAvoided('example', 'POST', route), false);
  });

  it('normalizes only pointer sources to touch without mutating the request', async function () {
    const pointers = [
      {type: 'pointer', id: 'default', actions: []},
      {type: 'pointer', id: 'empty', parameters: {}, actions: []},
      {type: 'pointer', id: 'finger', parameters: {pointerType: 'touch'}, actions: []},
      {type: 'pointer', id: 'mouse', parameters: {pointerType: 'mouse'}, actions: []},
      {
        type: 'pointer',
        id: 'stylus',
        parameters: {pointerType: 'pen'},
        actions: [{type: 'pointerDown', button: 0, tiltX: 20, pressure: 0.5}],
      },
    ];
    const key = {type: 'key', id: 'kb', actions: [{type: 'keyDown', value: 'a'}]};
    const wheel = {type: 'wheel', id: 'wheel', actions: [{type: 'scroll', x: 0, y: 0, deltaX: 0, deltaY: 10}]};
    const pause = {type: 'none', id: 'timer', actions: [{type: 'pause', duration: 10}]};
    const actions = [key, ...pointers, wheel, pause];
    const original = structuredClone(actions);
    await driver.performActions(actions);
    assert.deepEqual(actions, original);
    const touch = pointers.map(({type, id, actions}) => ({type, id, parameters: {pointerType: 'touch'}, actions}));
    assert.deepEqual(command.firstCall.args, ['/actions', 'POST', {actions: [key, ...touch, wheel, pause]}]);
  });

  it('rejects a non-array before proxying the request', async function () {
    await assert.rejects(driver.performActions({} as any), /Expected an array of input sources/);
    assert.equal(command.callCount, 0);
  });
});

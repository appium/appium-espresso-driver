import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('orientation commands', function () {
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

  it('should upper case the requested orientation', async function () {
    await driver.setOrientation('landscape' as any);
    assert.deepEqual(command.firstCall.args, ['/orientation', 'POST', {orientation: 'LANDSCAPE'}]);
  });

  it('should get the orientation', async function () {
    command.resolves('PORTRAIT');
    assert.equal(await driver.getOrientation(), 'PORTRAIT');
    assert.deepEqual(command.firstCall.args.slice(0, 2), ['/orientation', 'GET']);
  });

  it('should get the rotation', async function () {
    command.resolves({x: 0, y: 0, z: 90});
    assert.deepEqual(await driver.getRotation(), {x: 0, y: 0, z: 90});
    assert.deepEqual(command.firstCall.args.slice(0, 2), ['/rotation', 'GET']);
  });

  it('should set the rotation', async function () {
    await driver.setRotation(10, 20, 180);
    assert.deepEqual(command.firstCall.args, ['/rotation', 'POST', {x: 10, y: 20, z: 180}]);
  });
});

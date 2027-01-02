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

  it('keeps compatibility gestures touch-based without mutating the request', async function () {
    const pointers = [
      {type: 'pointer', id: 'default', actions: []},
      {type: 'pointer', id: 'empty', parameters: {}, actions: []},
      {type: 'pointer', id: 'null', parameters: null, actions: []},
      {type: 'pointer', id: 'unknown', parameters: {pointerType: 'unknown'}, actions: []},
      {type: 'pointer', id: 'finger', parameters: {pointerType: 'touch'}, actions: []},
      {type: 'pointer', id: 'pen', parameters: {pointerType: 'pen'}, actions: []},
      {type: 'pointer', id: 'mouse', parameters: {pointerType: 'mouse'}, actions: []},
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

  it('preserves an explicit pen and its properties across requests', async function () {
    driver.opts.useNativePointerTypes = true;
    const pen = {type: 'pointer', id: 'stylus', parameters: {pointerType: 'pen'}};
    const press = {
      ...pen,
      actions: [
        {type: 'pointerMove', x: 20, y: 30, duration: 0},
        {type: 'pointerDown', button: 0, pressure: 0.5, tiltX: 20},
      ],
    };
    const release = {...pen, actions: [{type: 'pointerUp', button: 0}]};
    const original = structuredClone([press, release]);
    await driver.performActions([press]);
    await driver.performActions([release]);
    assert.deepEqual([press, release], original);
    assert.deepEqual(
      command.args,
      original.map((source) => ['/actions', 'POST', {actions: [source]}]),
    );
  });

  it('only opts explicit mouse and pen sources into native input', async function () {
    driver.opts.useNativePointerTypes = true;
    const pointer = {type: 'pointer', actions: []};
    const omitted = {...pointer, id: 'omitted'};
    const empty = {...pointer, id: 'empty', parameters: {}};
    const touch = {...pointer, id: 'finger', parameters: {pointerType: 'touch'}};
    const mouse = {...pointer, id: 'mouse', parameters: {pointerType: 'mouse', extra: true}};
    const key = {type: 'key', id: 'keyboard', actions: []};
    const actions = [omitted, empty, touch, mouse, key];
    const original = structuredClone(actions);
    await driver.performActions(actions);
    assert.deepEqual(actions, original);
    assert.deepEqual(command.firstCall.args, [
      '/actions',
      'POST',
      {actions: [{...touch, id: 'omitted'}, {...touch, id: 'empty'}, touch, mouse, key]},
    ]);
  });

  it('rejects malformed native pointer parameters before dispatching any source', async function () {
    driver.opts.useNativePointerTypes = true;
    for (const parameters of [null, [], 'mouse', 1, {pointerType: null}, {pointerType: 'unknown'}]) {
      await assert.rejects(
        driver.performActions([
          {type: 'key', id: 'keyboard', actions: [{type: 'keyDown', value: 'a'}]},
          {type: 'pointer', id: 'invalid', parameters, actions: []},
        ]),
        {name: 'InvalidArgumentError'},
      );
    }
    assert.equal(command.callCount, 0);
  });

  it('rejects a non-array before proxying the request', async function () {
    await assert.rejects(driver.performActions({} as any), /Expected an array of input sources/);
    assert.equal(command.callCount, 0);
  });
});

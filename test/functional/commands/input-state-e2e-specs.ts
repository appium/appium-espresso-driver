import assert from 'node:assert/strict';
import {after, before, beforeEach, describe, it} from 'node:test';

import axios from 'axios';
import type {Browser} from 'webdriverio';

import {amendCapabilities, APIDEMO_CAPS, GENERIC_CAPS} from '../desired.js';
import {initSession, deleteSession, HOST, PORT, E2E_TEST_TIMEOUT} from '../helpers/session.js';

interface Report {
  revision: number;
  clicks: number;
  longClicks: number;
  lastClicked: string;
  activePointers: number;
  events: {
    action: string;
    source: number;
    buttonState: number;
    downTime: number;
    pointers: {id: number; x: number; y: number; pressure: number; size: number; toolType: number}[];
  }[];
}

describe('W3C touch source state', {timeout: E2E_TEST_TIMEOUT}, function () {
  let driver: Browser;
  const elementKey = 'element-6066-11e4-a52e-4f735466cecf';
  const pkg = 'io.appium.android.apis';
  const control = (id: string) => driver.$(`id=${pkg}:id/${id}`);
  const down = {type: 'pointerDown', button: 0};
  const up = {type: 'pointerUp', button: 0};
  const snapshot = async () => JSON.parse(await control('event_history').getText()) as Report;
  async function report(button = 'input_read') {
    const {revision} = await snapshot();
    await control(button).click();
    return await driver.waitUntil(async () => {
      const current = await snapshot();
      return current.revision > revision && current;
    });
  }
  async function move(id: string) {
    const r = await driver.getElementRect((await control(id)).elementId);
    return {
      type: 'pointerMove',
      duration: 0,
      origin: 'viewport',
      x: Math.floor(r.x + r.width / 2),
      y: Math.floor(r.y + r.height / 2),
    };
  }
  function pointer(id: string, ...actions: Record<string, unknown>[]) {
    return {type: 'pointer', id, parameters: {pointerType: 'touch'}, actions};
  }
  function post(...actions: Record<string, unknown>[]) {
    // Send exactly once, including when checking a rejected sequence.
    return axios.post(`http://${HOST}:${PORT}/session/${driver.sessionId}/actions`, {actions});
  }
  function send(...actions: Record<string, unknown>[]) {
    return post(pointer('finger', ...actions));
  }
  before(async () => {
    const installed = process.env.APPIUM_SKIP_SERVER_INSTALLATION === 'true';
    driver = await initSession(
      amendCapabilities(installed ? GENERIC_CAPS : APIDEMO_CAPS, {
        'appium:appPackage': pkg,
        'appium:appActivity': '.view.InputEvents',
        'appium:useNativePointerTypes': true,
        ...(process.env.APPIUM_SYSTEM_PORT && {'appium:systemPort': Number(process.env.APPIUM_SYSTEM_PORT)}),
        ...(process.env.ANDROID_SERIAL && {'appium:udid': process.env.ANDROID_SERIAL}),
        ...(installed && {
          'appium:skipServerInstallation': true,
          'appium:skipUninstall': true,
          'appium:noReset': true,
        }),
      }),
    );
    await control('event_history').waitForExist({timeout: 15000});
  });
  after(deleteSession);
  beforeEach(async () => {
    await driver.releaseActions();
    assert.equal((await report('input_reset')).events.length, 0);
  });
  for (const [name, offset, relative, dx, dy] of [
    ['the element center when both offsets are omitted', {}, {}, 0, 0],
    ['both supplied offsets when each move omits one axis', {x: 6}, {y: -4}, 6, -4],
  ] as const) {
    it(`taps with the default button using ${name}`, async () => {
      const check = await move('input_check');
      const origin = {[elementKey]: (await control('input_check')).elementId};
      await send(
        {type: 'pointerMove', origin, ...offset},
        {type: 'pointerMove', origin: 'pointer', ...relative},
        {type: 'pointerDown'},
        {type: 'pointerUp'},
      );
      const {events, clicks, activePointers} = await report();
      assert.deepEqual(
        events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_UP'],
      );
      for (const event of events) {
        assert.equal(event.source, 0x1002); // SOURCE_TOUCHSCREEN
        assert.equal(event.buttonState, 0);
        assert.equal(event.downTime, events[0].downTime);
        assert.equal(event.pointers.length, 1);
        const [finger] = event.pointers;
        assert.equal(finger.toolType, 1); // TOOL_TYPE_FINGER
        assert.equal(finger.id, events[0].pointers[0].id);
        assert.ok(Math.abs(finger.x - (check.x + dx)) <= 1);
        assert.ok(Math.abs(finger.y - (check.y + dy)) <= 1);
      }
      assert.equal(activePointers, 0);
      assert.equal(clicks, 1);
      assert.equal(await control('input_check').getAttribute('checked'), 'true');
    });
  }
  for (const [name, invalid] of [
    ['unknown element', {type: 'pointerMove', x: 0, y: 0, origin: {[elementKey]: 'unknown'}}],
    ['invalid pressure', {...down, pressure: 1.1}],
    ['null button', {type: 'pointerDown', button: null}],
    ['missing viewport coordinate', {type: 'pointerMove', x: 0}],
    ['non-numeric pointer offset', {type: 'pointerMove', origin: 'pointer', y: '0'}],
    ['fractional duration', {type: 'pause', duration: 1.5}],
  ] as const) {
    it(`rejects ${name} before tapping the checkbox`, async () => {
      const check = await move('input_check');
      await assert.rejects(
        send(check, down, up, invalid),
        (err: unknown) =>
          axios.isAxiosError(err) &&
          err.response?.status === (name === 'unknown element' ? 404 : 400) &&
          err.response.data.value.error === (name === 'unknown element' ? 'no such element' : 'invalid argument'),
      );
      const r = await report();
      assert.deepEqual(r.events, []);
      assert.equal(r.clicks, 0);
      assert.equal(await control('input_check').getAttribute('checked'), 'false');
      await send(check, down, up);
      assert.equal((await report()).clicks, 1);
      assert.equal(await control('input_check').getAttribute('checked'), 'true');
    });
  }
  for (const phase of ['down', 'up'] as const) {
    it(`rejects a mixed tick before pointer ${phase} or Shift reaches the checkbox`, async () => {
      const check = await move('input_check');
      const pause = {type: 'pause'};
      const lead = phase === 'down' ? [pause] : [pause, pause];
      const finger = phase === 'down' ? [check, down] : [check, down, up];
      await assert.rejects(
        post(
          pointer('finger', ...finger),
          {type: 'key', id: 'keyboard', actions: [...lead, {type: 'keyDown', value: '\uE008'}]},
          pointer('other', ...lead, {...check, x: -1}),
        ),
        (err: unknown) => axios.isAxiosError(err) && err.response?.data.value.error === 'move target out of bounds',
      );
      const {events, clicks, activePointers} = await report();
      assert.equal(await control('input_check').getAttribute('checked'), 'false');
      assert.equal(clicks, 0);
      assert.equal(activePointers, 0);
      assert.deepEqual(
        events.map((e) => e.action),
        phase === 'down' ? [] : ['ACTION_DOWN', 'ACTION_CANCEL'],
      );
      await send(check, down, up);
      assert.equal((await report()).clicks, 1);
      assert.equal(await control('input_check').getAttribute('checked'), 'true');
    });
  }
  it('preserves a held finger when another move fails before a queued down', async () => {
    await send(await move('input_check'), down);
    await assert.rejects(
      post(pointer('c', down), pointer('b', {type: 'pointerMove', x: -10, y: 20})),
      (e: unknown) => axios.isAxiosError(e) && e.response?.data.value.error === 'move target out of bounds',
    );
    await send(up);
    const r = await report();
    assert.deepEqual(
      r.events.map((e) => e.action),
      ['ACTION_DOWN', 'ACTION_UP'],
    );
    assert.equal(r.events[0].downTime, r.events[1].downTime);
    assert.equal(r.clicks, 1);
    assert.equal(r.activePointers, 0);
    assert.equal(await control('input_check').getAttribute('checked'), 'true');
  });
  it('releases a held touch once and allows its ID to be reused', async () => {
    await send(await move('input_check'), {...down, pressure: 0.5, size: 0.25});
    await driver.releaseActions();
    await driver.releaseActions();
    await post({type: 'none', id: 'finger', actions: [{type: 'pause', duration: 0}]});
    const r = await report();
    assert.deepEqual(
      r.events.map((e) => e.action),
      ['ACTION_DOWN', 'ACTION_UP'],
    );
    assert.equal(r.events[0].downTime, r.events[1].downTime);
    for (const {pointers} of r.events) {
      assert.equal(pointers[0].pressure, 0.5);
      assert.equal(pointers[0].size, 0.25);
    }
    assert.equal(r.clicks, 1);
    assert.equal(r.activePointers, 0);
    assert.equal(await control('input_check').getAttribute('checked'), 'true');
  });
  it('rejects duplicate source IDs before dispatch', async () => {
    await assert.rejects(
      post(pointer('same', await move('input_check'), down, up), pointer('same', down)),
      (e: unknown) => axios.isAxiosError(e) && e.response?.data.value.error === 'invalid argument',
    );
    assert.deepEqual((await report()).events, []);
    assert.equal(await control('input_check').getAttribute('checked'), 'false');
  });
  for (const [pointerType, source, toolType, buttons] of [
    [undefined, 0x1002, 1, 0],
    ['touch', 0x1002, 1, 0],
    ['mouse', 0x2002, 3, 1],
    ['pen', 0x4002, 2, 0],
  ] as const) {
    it(`keeps the native mapping for ${pointerType ?? 'an omitted pointer type'} across two commands`, async () => {
      const device = {type: 'pointer', id: 'p', ...(pointerType && {parameters: {pointerType}})};
      await post({...device, actions: [await move('input_check'), {...down, pressure: 0.5}]});
      await post({...device, actions: [up]});
      const r = await report();
      assert.deepEqual(
        r.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_UP'],
      );
      assert.deepEqual(
        r.events.map((e) => e.buttonState),
        [buttons, 0],
      );
      for (const e of r.events) {
        assert.equal(e.source, source);
        assert.equal(e.pointers[0].toolType, toolType);
        assert.equal(e.downTime, r.events[0].downTime);
      }
      assert.equal(r.events[0].pointers[0].pressure, 0.5);
      assert.equal(r.clicks, 1);
      assert.equal(r.activePointers, 0);
      assert.equal(await control('input_check').getAttribute('checked'), 'true');
    });
  }
  it('keeps the pen barrel separate from tip contact', async () => {
    const pen = {type: 'pointer', id: 'pen', parameters: {pointerType: 'pen'}};
    const barrelDown = {...down, button: 2};
    const barrelUp = {...up, button: 2};
    const check = await move('input_check');
    await post({...pen, actions: [check, barrelDown, barrelUp]});
    assert.deepEqual((await report()).events, []);
    assert.equal(await control('input_check').getAttribute('checked'), 'false');

    await post({...pen, actions: [check, down, barrelDown, up]});
    await post({...pen, actions: [await move('input_pad'), barrelUp]});
    const r = await report();
    assert.deepEqual(
      r.events.map((e) => [e.action, e.buttonState]),
      [
        ['ACTION_DOWN', 0],
        ['ACTION_MOVE', 0x20],
        ['ACTION_UP', 0x20],
      ],
    );
    assert.equal(r.clicks, 1);
    assert.equal(r.activePointers, 0);
    assert.equal(await control('input_check').getAttribute('checked'), 'true');
  });
  for (const pointerType of ['touch', 'pen']) {
    it(`drops the old ${pointerType} press when rotation replaces the activity`, async () => {
      const orientation = await driver.getOrientation();
      const rotated = orientation === 'PORTRAIT' ? 'LANDSCAPE' : 'PORTRAIT';
      const device = {type: 'pointer', id: 'held', parameters: {pointerType}};
      const press = async (...actions: Record<string, unknown>[]) => post({...device, actions});
      try {
        await press(await move('input_check'), down);
        await driver.setOrientation(rotated);
        await driver.waitUntil(async () => (await driver.getOrientation()) === rotated);
        await control('input_check').waitForDisplayed();
        if (pointerType === 'pen') {
          await press(up);
        } else {
          // A retried DELETE can hide a failure if the first attempt already reset the sources.
          await axios.delete(`http://${HOST}:${PORT}/session/${driver.sessionId}/actions`);
        }
        assert.equal(await control('input_check').getAttribute('checked'), 'false');
        await press(await move('input_check'), down, up);
        const r = await report();
        assert.deepEqual(
          r.events.map((e) => e.action),
          ['ACTION_DOWN', 'ACTION_UP'],
        );
        assert.equal(r.events[0].source, pointerType === 'pen' ? 0x4002 : 0x1002);
        assert.equal(r.events[0].downTime, r.events[1].downTime);
        assert.equal(r.activePointers, 0);
        assert.equal(r.clicks, 1);
        assert.equal(await control('input_check').getAttribute('checked'), 'true');
      } finally {
        await driver.setOrientation(orientation);
        await driver.waitUntil(async () => (await driver.getOrientation()) === orientation);
      }
    });
  }
  it('releases the pen eraser as an eraser across commands', async () => {
    const pen = {type: 'pointer', id: 'pen', parameters: {pointerType: 'pen'}};
    await post({...pen, actions: [await move('input_check'), {...down, button: 5}]});
    await driver.releaseActions();
    const r = await report();
    assert.deepEqual(
      r.events.map((e) => e.action),
      ['ACTION_DOWN', 'ACTION_UP'],
    );
    for (const event of r.events) {
      assert.equal(event.source, 0x4002); // SOURCE_STYLUS
      assert.equal(event.pointers[0].toolType, 4); // TOOL_TYPE_ERASER
      assert.equal(event.buttonState, 0);
      assert.equal(event.downTime, r.events[0].downTime);
    }
    assert.equal(r.clicks, 1);
    assert.equal(r.activePointers, 0);
    assert.equal(await control('input_check').getAttribute('checked'), 'true');
  });
  it('keeps W3C touch buttons out of the Android mouse button mask', async () => {
    await send(await move('input_check'), {...down, button: 2}, down, up, {...up, button: 2});
    const r = await report();
    assert.deepEqual(
      r.events.map((e) => [e.action, e.buttonState]),
      [
        ['ACTION_DOWN', 0],
        ['ACTION_UP', 0],
      ],
    );
    assert.equal(r.clicks, 1);
    assert.equal(r.activePointers, 0);
    assert.equal(await control('input_check').getAttribute('checked'), 'true');
  });
  it('moves the first button after releasing the second and preserves touch properties', async () => {
    const end = await move('input_pad');
    await send(
      await move('input_check'),
      {...down, pressure: 0.5, size: 0.25},
      {...down, button: 1},
      {...up, button: 1},
      {...end, pressure: 0.75, size: 0.5},
      up,
    );
    const {events, activePointers, clicks} = await report();
    assert.deepEqual(
      events.map((e) => e.action),
      ['ACTION_DOWN', 'ACTION_MOVE', 'ACTION_UP'],
    );
    for (const event of events) {
      assert.equal(event.source, 0x1002);
      assert.equal(event.downTime, events[0].downTime);
      assert.equal(event.pointers.length, 1);
      assert.equal(event.pointers[0].id, events[0].pointers[0].id);
      assert.equal(event.pointers[0].toolType, 1);
    }
    const [first, moved, last] = events.map((e) => e.pointers[0]);
    assert.deepEqual([first.pressure, first.size, moved.pressure, moved.size], [0.5, 0.25, 0.75, 0.5]);
    // API 26 may resample fast motion. Check the actual destination on screen.
    // InputLifetimeTest checks the exact coordinates sent to UiController.
    const pad = await driver.getElementRect((await control('input_pad')).elementId);
    assert.ok(last.x >= pad.x && last.x < pad.x + pad.width);
    assert.ok(last.y >= pad.y && last.y < pad.y + pad.height);
    assert.equal(activePointers, 0);
    assert.equal(clicks, 0);
    assert.equal(await control('input_check').getAttribute('checked'), 'false');
  });
  it('holds the long-click target without firing a tap', async () => {
    const pause = {type: 'pause'};
    await post(pointer('finger', await move('input_hold'), down, pause, up), {
      type: 'none',
      id: 'clock',
      actions: [pause, pause, {...pause, duration: 1200}],
    });
    const r = await report();
    assert.equal(r.longClicks, 1);
    assert.equal(r.clicks, 0);
    assert.equal(r.activePointers, 0);
  });
  it('resolves an element at its move tick after the first tap shifts it', async () => {
    await driver.execute('mobile:startActivity', {appPackage: pkg, appActivity: '.view.GestureTiming'});
    const target = await control('input_target');
    await target.waitForExist({timeout: 15000});
    const origin = {'element-6066-11e4-a52e-4f735466cecf': target.elementId};
    await send(
      await move('input_shift'),
      down,
      up,
      {type: 'pause', duration: 500},
      {type: 'pointerMove', origin, x: 0, y: 0, duration: 0},
      down,
      up,
    );
    const r = await report();
    assert.equal(r.clicks, 2);
    assert.equal(r.lastClicked, 'input_target');
    assert.equal(r.activePointers, 0);
  });
  it('scrolls a native ScrollView in both directions from a wheel origin', async () => {
    await driver.execute('mobile:startActivity', {appPackage: pkg, appActivity: '.view.ScrollView2'});

    const view = await driver.$('//android.widget.ScrollView');
    await view.waitForExist({timeout: 10000});
    const origin = {'element-6066-11e4-a52e-4f735466cecf': view.elementId};
    const scroll = (deltaY: number, duration: number) =>
      post({
        type: 'wheel',
        id: 'wheel',
        actions: [{type: 'scroll', origin, x: 0, y: 0, deltaX: 0, deltaY, duration}],
      });
    const layout = await control('layout');
    const top = async () => (await driver.getElementRect(layout.elementId)).y;
    const start = await top();
    await scroll(160, 0);
    await driver.waitUntil(async () => (await top()) === start - 160);

    await scroll(-160, 120);
    await driver.waitUntil(async () => (await top()) === start);
  });
});

import assert from 'node:assert/strict';
import {describe, it, before, after, beforeEach} from 'node:test';

import {asyncmap} from 'asyncbox';
import axios from 'axios';
import type {Browser} from 'webdriverio';

import {APIDEMO_CAPS} from '../desired.js';
import {initSession, deleteSession, HOST, PORT, E2E_TEST_TIMEOUT} from '../helpers/session.js';

interface InputEventPointer {
  id: number;
  x: number;
  y: number;
}

interface InputEventRecord {
  action: string;
  actionIndex: number;
  downTime: number;
  pointers: InputEventPointer[];
}

interface InputEventsReport {
  revision: number;
  activePointers: number;
  clicks: number;
  lastClicked: string;
  events: InputEventRecord[];
}

interface Point {
  x: number;
  y: number;
}

const APIDEMOS_PACKAGE = 'io.appium.android.apis';
const ELEMENT_KEY = 'element-6066-11e4-a52e-4f735466cecf';
const RECORDER_START_TIMEOUT_MS = 15000;
const REPORT_TIMEOUT_MS = 10000;
// Use a drag speed that keeps resampling near the target on API 26.
const DRAG_DURATION_MS = 250;
const OUT_OF_BOUNDS_OFFSET = 1000;
const COORD_TOLERANCE_PX = 1;

describe('touch actions -', {timeout: E2E_TEST_TIMEOUT}, function () {
  let driver: Browser;
  let sessionId: string;

  before(async function () {
    driver = await initSession(APIDEMO_CAPS);
    sessionId = await driver.sessionId;
  });
  after(async function () {
    await deleteSession();
  });

  async function startListActivity() {
    await driver.execute('mobile:startActivity', {
      appPackage: APIDEMOS_PACKAGE,
      appActivity: '.view.List5',
    });
  }

  async function startFingerPaintActivity() {
    await driver.execute('mobile:startActivity', {
      appPackage: APIDEMOS_PACKAGE,
      appActivity: '.graphics.FingerPaint',
    });
  }

  async function startSplitTouchActivity() {
    await driver.execute('mobile:startActivity', {
      appPackage: APIDEMOS_PACKAGE,
      appActivity: '.view.SplitTouchView',
    });
  }

  async function startDragAndDropActivity() {
    await driver.execute('mobile:startActivity', {
      appPackage: APIDEMOS_PACKAGE,
      appActivity: '.view.DragAndDropDemo',
    });
  }

  async function startTextSwitcherActivity() {
    await driver.execute('mobile:startActivity', {
      appPackage: APIDEMOS_PACKAGE,
      appActivity: '.view.TextSwitcher1',
    });
  }

  async function startInputEventsActivity() {
    await driver.execute('mobile:startActivity', {
      appPackage: APIDEMOS_PACKAGE,
      appActivity: '.view.InputEvents',
    });
  }

  async function getScrollData() {
    const els = (await driver.$$(
      await driver.findElements('class name', 'android.widget.TextView'),
    )) as unknown as any[];

    // the last element is the title of the view, and often the
    // second-to-last is actually off the screen
    const startEl = els[els.length - 3];
    const {x: startX, y: startY} = await startEl.getLocation();

    const endEl = els[0]!;
    const {x: endX, y: endY} = await endEl.getLocation();

    return {startX, startY, endX, endY, startEl, endEl};
  }

  let idCounter = 0;

  const performAction = async function (pointerType: string, ...actionsArrays: any[]) {
    const actionsRoot: any[] = [];

    for (const actions of actionsArrays) {
      actionsRoot.push({
        type: 'pointer',
        id: `id_${idCounter++}`,
        parameters: {
          pointerType,
        },
        actions,
      });
    }

    await axios({
      method: 'POST',
      url: `http://${HOST}:${PORT}/session/${sessionId}/actions`,
      data: {actions: actionsRoot},
    });
  };

  const performTouchAction = async function (...actionsArrays: any[]) {
    return await performAction('touch', ...actionsArrays);
  };

  describe('fingerpaint', function () {
    beforeEach(startFingerPaintActivity);

    it('should draw the letter L on fingerpaint', async function () {
      const canvas = await driver.$(await driver.findElement('id', 'android:id/content'));
      const {x, y} = await canvas.getLocation();
      const {height, width} = await canvas.getSize();

      const startX = x + 10;
      const startY = y + 10;
      const endX = x + width - 10;
      const endY = y + Math.round(height / 2);

      const touchActions = [
        {type: 'pointerMove', duration: 1000, x: startX, y: startY},
        {type: 'pointerDown', button: 0},
        {type: 'pointerMove', duration: 1000, x: startX, y: endY},
        {type: 'pause', duration: 1000},
        {type: 'pointerMove', duration: 1000, x: endX, y: endY},
        {type: 'pointerCancel', button: 0},
      ];
      await performTouchAction(touchActions as any);
    });

    it('should draw two parallel lines on fingerpaint', async function () {
      const canvas = await driver.$(await driver.findElement('id', 'android:id/content'));
      const {x, y} = await canvas.getLocation();
      const {height, width} = await canvas.getSize();

      const touchActions = [10, width - 10].reduce<any[]>(function (touchActions, xOffset) {
        touchActions.push([
          {type: 'pointerMove', x: x + xOffset, y: y + 10},
          {type: 'pointerDown', button: 0},
          {type: 'pointerMove', duration: 2000, x: x + xOffset, y: y + Math.round(height / 2)},
          {type: 'pointerUp', button: 0},
        ]);
        return touchActions;
      }, []);
      await performTouchAction(...(touchActions as any));
    });
  });

  describe('scrolling/swiping', function () {
    describe('single', function () {
      beforeEach(startListActivity);

      it('should swipe up menu', async function () {
        const {startX, startY, endX, endY} = await getScrollData();

        const actions = [
          {type: 'pointerMove', duration: 0, x: startX + 5, y: startY + 5},
          {type: 'pointerDown', button: 0},
          {type: 'pointerMove', duration: 100, x: endX + 5, y: endY + 5},
          {type: 'pointerUp', button: 0},
        ];
        await performTouchAction(actions as any);
      });

      it('should swipe up menu when pointerType is mouse', async function () {
        const {startX, startY, endX, endY} = await getScrollData();

        const actions = [
          {type: 'pointerMove', duration: 0, x: startX + 5, y: startY + 5},
          {type: 'pointerDown', button: 0},
          {type: 'pointerMove', duration: 100, x: endX + 5, y: endY + 5},
          {type: 'pointerUp', button: 0},
        ];
        await performAction('mouse', actions);
      });
    });

    describe('multiple', function () {
      beforeEach(startSplitTouchActivity);
      it('should do multiple scrolls on multiple views', async function () {
        const els = await driver.findElements('class name', 'android.widget.ListView');

        const actions = await asyncmap(els, async function (ref) {
          const elementId = ref['element-6066-11e4-a52e-4f735466cecf'];
          const {height} = await driver.getElementRect(elementId);

          const yMove = Math.round(height / 2) - 10;

          const action = [
            {type: 'pointerMove', origin: {'element-6066-11e4-a52e-4f735466cecf': elementId}},
            {type: 'pointerDown', button: 0},
            {
              type: 'pointerMove',
              origin: {'element-6066-11e4-a52e-4f735466cecf': elementId},
              x: 10,
              y: -yMove,
              duration: 3000,
            },
            {type: 'pointerUp', button: 0},
          ];
          return action;
        });

        await performTouchAction(...(actions as any));
      });
    });

    it('should swipe on drag and drop', async function () {
      await startDragAndDropActivity();

      const el = await driver.$(await driver.findElement('id', 'io.appium.android.apis:id/drag_dot_1'));
      const {x, y} = await el.getLocation();

      const touchActions = [
        {type: 'pointerMove', duration: 0, x: x + 30, y: y + 30},
        {type: 'pointerDown', button: 0},
        {type: 'pointerMove', duration: 100, x: x + 10, y: y + 10},
        {type: 'pointerUp', button: 0},
      ];
      await performTouchAction(touchActions as any);
    });
  });

  describe('touches', function () {
    let nextEl: WebdriverIO.Element;

    beforeEach(async function () {
      await startTextSwitcherActivity();

      assert.ok(await driver.$("//*[@text='0']"));

      nextEl = await driver.$('~Next');
    });
    it('should touch down and up', async function () {
      const {x, y} = await nextEl.getLocation();

      const touchActions = [
        {type: 'pointerMove', duration: 100, x: x + 10, y: y + 10},
        {type: 'pointerDown', button: 0},
        {type: 'pause', duration: 3000},
        {type: 'pointerUp', button: 0},
      ];
      await performTouchAction(touchActions as any);

      assert.ok(await driver.$("//*[@text='1']"));
    });

    it('should touch down and up on an element by id', async function () {
      const touchActions = [
        {
          type: 'pointerMove',
          duration: 0,
          origin: {'element-6066-11e4-a52e-4f735466cecf': await nextEl.elementId},
        },
        {type: 'pointerDown', button: 0},
        {type: 'pause', duration: 100},
        {type: 'pointerUp', button: 0},
      ];
      await performTouchAction(touchActions);

      assert.ok(await driver.$("//*[@text='1']"));
    });
  });

  describe('input event recorder', function () {
    const DOWN = {type: 'pointerDown', button: 0} as const;
    const UP = {type: 'pointerUp', button: 0} as const;
    const CANCEL = {type: 'pointerCancel'} as const;
    const PAUSE = {type: 'pause', duration: 0} as const;

    let lastRevision = 0;
    let check: Point;
    let pad: Point;
    let android8: boolean;
    let padDrag: {start: Point; end: Point};
    let outOfBounds: Point;

    const getControl = (name: string) => driver.$(`id=${APIDEMOS_PACKAGE}:id/${name}`);
    const buildTouchSource = (id: string, actions: Record<string, unknown>[]) => ({
      type: 'pointer',
      id,
      parameters: {pointerType: 'touch'},
      actions,
    });
    const moveTo = (x: number, y: number, extra: Record<string, unknown> = {}) => ({
      type: 'pointerMove',
      duration: 0,
      origin: 'viewport',
      x,
      y,
      ...extra,
    });

    async function readSnapshot(): Promise<InputEventsReport> {
      return JSON.parse(await getControl('event_history').getText()) as InputEventsReport;
    }

    async function postActions(actions: Record<string, unknown>[]): Promise<void> {
      // Bypass WebdriverIO's automatic retries on HTTP 500 so each failing request runs once.
      await axios.post(`http://${HOST}:${PORT}/session/${sessionId}/actions`, {actions});
    }

    async function updateReport(button: 'input_read' | 'input_reset'): Promise<InputEventsReport> {
      const previousRevision = lastRevision;
      await getControl(button).click();
      const report = await driver.waitUntil(
        async () => {
          const current = await readSnapshot();
          return current.revision > previousRevision ? current : false;
        },
        {
          timeout: REPORT_TIMEOUT_MS,
          timeoutMsg: `InputEvents revision did not advance after clicking ${button}`,
        },
      );
      lastRevision = report.revision;
      return report;
    }

    async function getControlRect(name: string) {
      const el = await getControl(name);
      return await driver.getElementRect(await el.elementId);
    }

    async function getControlCenter(name: string): Promise<Point> {
      const rect = await getControlRect(name);
      return {
        x: Math.floor(rect.x + rect.width / 2),
        y: Math.floor(rect.y + rect.height / 2),
      };
    }

    function assertDragEnd(point: Point, start: Point, end: Point) {
      // Android 8 can resample a fast move and retain that X on UP. Keep the
      // stationary axis strict and check exact injected coordinates in Robolectric.
      const tolerance = android8 ? Math.max(COORD_TOLERANCE_PX, (end.x - start.x) / 20) : COORD_TOLERANCE_PX;
      assert.ok(Math.abs(point.x - end.x) <= tolerance, `Expected x=${end.x} ± ${tolerance}, got ${point.x}`);
      assert.ok(Math.abs(point.y - end.y) <= COORD_TOLERANCE_PX);
    }

    async function getPadDragPoints(): Promise<{start: Point; end: Point}> {
      const rect = await getControlRect('input_pad');
      const y = Math.floor(rect.y + rect.height / 2);
      return {
        start: {x: Math.floor(rect.x + rect.width / 4), y},
        end: {x: Math.floor(rect.x + (rect.width * 3) / 4), y},
      };
    }

    before(async function () {
      const info = (await driver.execute('mobile: deviceInfo')) as {apiVersion: string};
      android8 = Number(info.apiVersion) === 26;
      await startInputEventsActivity();
      const initial = await driver.waitUntil(
        async () => {
          const report = await readSnapshot();
          return report.revision >= 1 ? report : false;
        },
        {
          timeout: RECORDER_START_TIMEOUT_MS,
          timeoutMsg: 'InputEvents recorder did not publish its initial snapshot',
        },
      );
      lastRevision = initial.revision;
      check = await getControlCenter('input_check');
      pad = await getControlCenter('input_pad');
      padDrag = await getPadDragPoints();
      const win = await driver.getWindowRect();
      outOfBounds = {x: win.width + OUT_OF_BOUNDS_OFFSET, y: win.height + OUT_OF_BOUNDS_OFFSET};
    });

    beforeEach(async function () {
      await driver.releaseActions();
      const report = await updateReport('input_reset');
      assert.strictEqual(report.events.length, 0);
      assert.strictEqual(report.activePointers, 0);
    });

    after(async function () {
      await driver.releaseActions();
    });

    it('should tap with two fingers sequentially without re-pressing the first', async function () {
      await driver.performActions([
        buildTouchSource('a', [moveTo(check.x, check.y), DOWN, UP]),
        buildTouchSource('b', [PAUSE, PAUSE, PAUSE, moveTo(pad.x, pad.y), DOWN, UP]),
      ]);

      const report = await updateReport('input_read');
      assert.deepStrictEqual(
        report.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_UP', 'ACTION_DOWN', 'ACTION_UP'],
      );
      assert.ok(report.events.every((e) => e.pointers.length === 1));
      assert.strictEqual(report.clicks, 2);
      assert.strictEqual(report.activePointers, 0);
      assert.strictEqual(report.lastClicked, 'input_pad');
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });

    it('should keep a second finger active when the first lifts and continue dragging', async function () {
      const {start: padStart, end: padEnd} = padDrag;

      await driver.performActions([
        buildTouchSource('a', [moveTo(check.x, check.y), DOWN, UP]),
        buildTouchSource('b', [
          moveTo(padStart.x, padStart.y),
          DOWN,
          PAUSE,
          moveTo(padEnd.x, padEnd.y, {duration: DRAG_DURATION_MS}),
          UP,
        ]),
      ]);

      const report = await updateReport('input_read');
      const {events} = report;
      assert.ok(events.length >= 5, `Expected at least 5 events, got ${events.length}`);
      assert.deepStrictEqual(
        events.slice(0, 3).map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_POINTER_DOWN', 'ACTION_POINTER_UP'],
      );
      assert.strictEqual(events[1].actionIndex, 1);
      assert.strictEqual(events[2].actionIndex, 0);
      assert.strictEqual(events[events.length - 1].action, 'ACTION_UP');

      const middleEvents = events.slice(3, -1);
      assert.ok(middleEvents.every((e) => e.action === 'ACTION_MOVE'));

      const secondPointerId = events[1].pointers[events[1].actionIndex].id;
      for (const event of [...middleEvents, events[events.length - 1]]) {
        assert.strictEqual(event.pointers.length, 1);
        assert.strictEqual(event.pointers[0].id, secondPointerId);
      }
      assert.ok(events.every((e) => e.downTime === events[0].downTime));
      assertDragEnd(events[events.length - 1].pointers[0], padStart, padEnd);
      assert.strictEqual(report.activePointers, 0);
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });

    it('should keep a held finger active while another taps across separate requests', async function () {
      await driver.performActions([buildTouchSource('a', [moveTo(check.x, check.y), DOWN])]);
      await driver.performActions([buildTouchSource('b', [moveTo(pad.x, pad.y), DOWN, UP])]);
      await driver.performActions([buildTouchSource('a', [UP])]);

      const report = await updateReport('input_read');
      assert.deepStrictEqual(
        report.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_POINTER_DOWN', 'ACTION_POINTER_UP', 'ACTION_UP'],
      );
      assert.strictEqual(report.events[1].actionIndex, 1);
      assert.strictEqual(report.events[2].actionIndex, 1);
      assert.ok(report.events.every((e) => e.downTime === report.events[0].downTime));
      assert.strictEqual(report.clicks, 2);
      assert.strictEqual(report.lastClicked, 'input_check');
      assert.strictEqual(report.activePointers, 0);
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });

    it('should preserve touch state across separate requests for a split drag', async function () {
      const {start: padStart, end: padEnd} = padDrag;

      await driver.performActions([buildTouchSource('a', [moveTo(padStart.x, padStart.y), DOWN])]);
      // Use one move to isolate state across requests from timed gesture interpolation on API 26.
      await driver.performActions([buildTouchSource('a', [moveTo(padEnd.x, padEnd.y)])]);
      await driver.performActions([buildTouchSource('a', [UP])]);

      const report = await updateReport('input_read');
      const {events} = report;
      assert.ok(events.length >= 3, `Expected at least 3 events, got ${events.length}`);
      assert.strictEqual(events[0].action, 'ACTION_DOWN');
      assert.strictEqual(events[events.length - 1].action, 'ACTION_UP');
      const moves = events.slice(1, -1);
      assert.ok(moves.every((e) => e.action === 'ACTION_MOVE'));
      assert.ok(events.every((e) => e.downTime === events[0].downTime));
      assert.ok(events.every((e) => e.pointers.length === 1 && e.pointers[0].id === events[0].pointers[0].id));
      const {x, y} = events[events.length - 1].pointers[0];
      assert.ok(Math.abs(x - padEnd.x) <= COORD_TOLERANCE_PX, `Expected x near ${padEnd.x}, got ${x}`);
      assert.ok(Math.abs(y - padEnd.y) <= COORD_TOLERANCE_PX, `Expected y near ${padEnd.y}, got ${y}`);
      assert.strictEqual(report.activePointers, 0);
    });

    it('should release held fingers and reset source state on DELETE /actions', async function () {
      await driver.performActions([
        buildTouchSource('a', [moveTo(check.x, check.y), DOWN]),
        buildTouchSource('b', [moveTo(pad.x, pad.y), DOWN]),
      ]);
      await driver.releaseActions();
      // A repeat release with no active inputs must be a no-op.
      await driver.releaseActions();

      const releaseReport = await updateReport('input_read');
      assert.deepStrictEqual(
        releaseReport.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_POINTER_DOWN', 'ACTION_POINTER_UP', 'ACTION_UP'],
      );
      assert.strictEqual(releaseReport.events[2].actionIndex, 1);
      assert.ok(releaseReport.events.every((e) => e.downTime === releaseReport.events[0].downTime));
      assert.strictEqual(releaseReport.activePointers, 0);
      assert.strictEqual(releaseReport.clicks, 2);
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');

      await updateReport('input_reset');

      // After release, source id 'a' can switch types and 'b' starts from (0, 0).
      await driver.performActions([{type: 'key', id: 'a', actions: [PAUSE]}]);
      await driver.performActions([buildTouchSource('b', [moveTo(check.x, check.y, {origin: 'pointer'}), DOWN, UP])]);

      const reuseReport = await updateReport('input_read');
      assert.deepStrictEqual(
        reuseReport.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_UP'],
      );
      assert.ok(Math.abs(reuseReport.events[0].pointers[0].x - check.x) <= COORD_TOLERANCE_PX);
      assert.ok(Math.abs(reuseReport.events[0].pointers[0].y - check.y) <= COORD_TOLERANCE_PX);
      assert.strictEqual(reuseReport.clicks, 1);
      assert.strictEqual(reuseReport.lastClicked, 'input_check');
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });

    it('should clear all pressed fingers on pointerCancel so another finger can tap', async function () {
      await driver.performActions([
        buildTouchSource('a', [moveTo(check.x, check.y), DOWN]),
        buildTouchSource('b', [moveTo(pad.x, pad.y), DOWN]),
      ]);
      await driver.performActions([buildTouchSource('a', [CANCEL])]);
      await driver.performActions([buildTouchSource('b', [moveTo(check.x, check.y), DOWN, UP])]);
      await driver.performActions([buildTouchSource('b', [moveTo(check.x, check.y), DOWN, UP])]);

      const report = await updateReport('input_read');
      assert.deepStrictEqual(
        report.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_POINTER_DOWN', 'ACTION_CANCEL', 'ACTION_DOWN', 'ACTION_UP', 'ACTION_DOWN', 'ACTION_UP'],
      );
      assert.strictEqual(report.events[2].pointers.length, 2);
      assert.strictEqual(report.clicks, 2);
      assert.strictEqual(report.lastClicked, 'input_check');
      assert.strictEqual(report.activePointers, 0);
    });

    it('should ignore pointerCancel from an idle source', async function () {
      await driver.performActions([buildTouchSource('a', [moveTo(check.x, check.y), DOWN])]);
      await driver.performActions([buildTouchSource('c', [CANCEL])]);
      await driver.performActions([buildTouchSource('a', [UP])]);

      const report = await updateReport('input_read');
      assert.deepStrictEqual(
        report.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_UP'],
      );
      assert.strictEqual(report.clicks, 1);
      assert.strictEqual(report.lastClicked, 'input_check');
      assert.strictEqual(report.activePointers, 0);
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });

    it('should cancel a pressed finger on an out-of-bounds move without clicking', async function () {
      await assert.rejects(
        postActions([buildTouchSource('a', [moveTo(check.x, check.y), DOWN, moveTo(outOfBounds.x, outOfBounds.y)])]),
        (err: any) => err.response?.data?.value?.error === 'move target out of bounds',
      );

      const failReport = await updateReport('input_read');
      assert.deepStrictEqual(
        failReport.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_CANCEL'],
      );
      assert.strictEqual(failReport.clicks, 0);
      assert.strictEqual(failReport.activePointers, 0);
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'false');

      await driver.performActions([buildTouchSource('a', [moveTo(check.x, check.y), DOWN, UP])]);

      const recoverReport = await updateReport('input_read');
      assert.deepStrictEqual(
        recoverReport.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_CANCEL', 'ACTION_DOWN', 'ACTION_UP'],
      );
      assert.strictEqual(recoverReport.clicks, 1);
      assert.strictEqual(recoverReport.lastClicked, 'input_check');
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });

    it('should keep a held finger down when another source targets an unknown element', async function () {
      await driver.performActions([buildTouchSource('a', [moveTo(check.x, check.y), DOWN])]);
      await assert.rejects(
        postActions([buildTouchSource('b', [moveTo(0, 0, {origin: {[ELEMENT_KEY]: 'unknown'}})])]),
        (err: any) => err.response?.data?.value?.error === 'no such element',
      );
      await driver.performActions([buildTouchSource('a', [moveTo(check.x + 1, check.y), UP])]);

      const report = await updateReport('input_read');
      assert.deepStrictEqual(
        report.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_MOVE', 'ACTION_UP'],
      );
      assert.strictEqual(report.clicks, 1);
      assert.strictEqual(report.lastClicked, 'input_check');
      assert.strictEqual(report.activePointers, 0);
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });

    it('should keep a pressed finger down when a later request is rejected before dispatch', async function () {
      await driver.performActions([buildTouchSource('a', [moveTo(check.x, check.y), DOWN])]);
      await assert.rejects(driver.performActions([buildTouchSource('a', [{type: 'pointerDown', button: -1}])]), {
        name: 'invalid argument',
      });
      await driver.performActions([buildTouchSource('a', [moveTo(check.x + 1, check.y), UP])]);

      const report = await updateReport('input_read');
      assert.deepStrictEqual(
        report.events.map((e) => e.action),
        ['ACTION_DOWN', 'ACTION_MOVE', 'ACTION_UP'],
      );
      assert.strictEqual(report.clicks, 1);
      assert.strictEqual(report.lastClicked, 'input_check');
      assert.strictEqual(report.activePointers, 0);
      assert.strictEqual(await getControl('input_check').getAttribute('checked'), 'true');
    });
  });
});

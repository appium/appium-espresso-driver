import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('element commands', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;

  async function execute(script: string, args: Record<string, any>): Promise<any> {
    return await (driver as any).execute(script, [args]);
  }

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    command = sandbox.stub().resolves('ok');
    driver.espresso = {jwproxy: {command}} as any;
  });

  afterEach(function () {
    sandbox.restore();
  });

  describe('mobile: type', function () {
    for (const text of ['テスト🎯', '  ', 0, false]) {
      it(`forwards ${JSON.stringify(text)} as text to the focused editor`, async function () {
        command.resolves(true);
        assert.equal(await execute('mobile: type', {text}), true);
        sinon.assert.calledOnceWithExactly(command, '/appium/device/type', 'POST', {text: String(text)});
      });
    }

    it('returns the server result for empty text', async function () {
      command.resolves(false);
      assert.equal(await execute('mobile: type', {text: ''}), false);
    });

    it('rejects missing or non-scalar text without sending input', async function () {
      await assert.rejects(execute('mobile: type', {}), {name: 'BadParametersError'});
      for (const args of [{text: null}, {text: []}, {text: {}}]) {
        await assert.rejects(execute('mobile: type', args), {name: 'InvalidArgumentError'});
      }
      sinon.assert.notCalled(command);
    });

    it('does not retry a rejected insertion', async function () {
      const error = new Error('Editor rejected input');
      command.rejects(error);
      await assert.rejects(execute('mobile: type', {text: 'hello'}), error);
      sinon.assert.calledOnce(command);
    });
  });

  describe('proxied mobile commands', function () {
    // every optional argument gets a distinct value, so swapped arguments are caught too
    const cases: [string, Record<string, any>, string, Record<string, any>][] = [
      [
        'mobile: swipe',
        {
          elementId: 'el1',
          direction: 'up',
          swiper: 'FAST',
          startCoordinates: 'CENTER',
          endCoordinates: 'TOP_CENTER',
          precisionDescriber: 'FINGER',
        },
        '/appium/execute_mobile/el1/swipe',
        {
          direction: 'up',
          element: 'el1',
          swiper: 'FAST',
          startCoordinates: 'CENTER',
          endCoordinates: 'TOP_CENTER',
          precisionDescriber: 'FINGER',
        },
      ],
      ['mobile: openDrawer', {elementId: 'el1', gravity: 3}, '/appium/execute_mobile/el1/open_drawer', {gravity: 3}],
      ['mobile: closeDrawer', {elementId: 'el1', gravity: 5}, '/appium/execute_mobile/el1/close_drawer', {gravity: 5}],
      [
        'mobile: setDate',
        {elementId: 'el1', year: 2026, monthOfYear: 12, dayOfMonth: 7},
        '/appium/execute_mobile/el1/set_date',
        {year: 2026, monthOfYear: 12, dayOfMonth: 7},
      ],
      [
        'mobile: setTime',
        {elementId: 'el1', hours: 13, minutes: 5},
        '/appium/execute_mobile/el1/set_time',
        {hours: 13, minutes: 5},
      ],
      [
        'mobile: flashElement',
        {elementId: 'el1', durationMillis: 50, repeatCount: 2},
        '/appium/execute_mobile/el1/flash',
        {durationMillis: 50, repeatCount: 2},
      ],
      [
        'mobile: clickAction',
        {
          elementId: 'el1',
          tapper: 'LONG',
          coordinatesProvider: 'CENTER',
          precisionDescriber: 'THUMB',
          inputDevice: 4098,
          buttonState: 1,
        },
        '/appium/execute_mobile/el1/click_action',
        {tapper: 'LONG', coordinatesProvider: 'CENTER', precisionDescriber: 'THUMB', inputDevice: 4098, buttonState: 1},
      ],
      [
        'mobile: navigateTo',
        {elementId: 'el1', menuItemId: '2'},
        '/appium/execute_mobile/el1/navigate_to',
        {menuItemId: '2'},
      ],
      [
        'mobile: scrollToPage',
        {elementId: 'el1', scrollTo: 'last', scrollToPage: 3, smoothScroll: true},
        '/appium/execute_mobile/el1/scroll_to_page',
        {scrollTo: 'last', scrollToPage: 3, smoothScroll: true},
      ],
    ];

    for (const [script, args, endpoint, payload] of cases) {
      it(`should proxy ${script} to ${endpoint}`, async function () {
        await execute(script, args);
        assert.deepEqual(command.firstCall.args, [endpoint, 'POST', payload]);
      });
    }

    it('should proxy mobile: dismissAutofill for the element', async function () {
      await execute('mobile: dismissAutofill', {elementId: 'el1'});
      // unlike the other commands, this one passes the full session route; the proxy strips the prefix
      assert.deepEqual(command.firstCall.args, [
        '/session/:sessionId/appium/execute_mobile/el1/dismiss_autofill',
        'POST',
        {},
      ]);
    });

    it('should proxy mobilePerformEditorAction to the device endpoint', async function () {
      await driver.mobilePerformEditorAction('search');
      assert.deepEqual(command.firstCall.args, ['/appium/device/perform_editor_action', 'POST', {action: 'search'}]);
    });
  });

  describe('mobile: navigateTo', function () {
    for (const menuItemId of [-1, '-1', 'abc']) {
      it(`should reject menuItemId ${JSON.stringify(menuItemId)}`, async function () {
        await assert.rejects(execute('mobile: navigateTo', {elementId: 'el1', menuItemId}), {
          name: 'InvalidArgumentError',
          message: /menuItemId/,
        });
        assert.equal(command.called, false);
      });
    }

    it('should accept menuItemId 0', async function () {
      await execute('mobile: navigateTo', {elementId: 'el1', menuItemId: 0});
      assert.deepEqual(command.firstCall.args[2], {menuItemId: 0});
    });
  });

  describe('mobile: scrollToPage', function () {
    it('should reject an unknown scrollTo value', async function () {
      await assert.rejects(execute('mobile: scrollToPage', {elementId: 'el1', scrollTo: 'middle'}), {
        name: 'InvalidArgumentError',
        message: /scrollTo/,
      });
      assert.equal(command.called, false);
    });

    it('should reject a negative scrollToPage', async function () {
      await assert.rejects(execute('mobile: scrollToPage', {elementId: 'el1', scrollToPage: -1}), {
        name: 'InvalidArgumentError',
        message: /scrollToPage/,
      });
      assert.equal(command.called, false);
    });

    it('should warn when both scrollTo and scrollToPage are given', async function () {
      const warn = sandbox.stub(driver.log, 'warn');
      await execute('mobile: scrollToPage', {elementId: 'el1', scrollTo: 'first', scrollToPage: 0});
      assert.equal(warn.calledOnce, true);
      assert.match(warn.firstCall.args[0], /scrollTo/);
    });

    for (const args of [{scrollToPage: 2}, {scrollTo: 'right'}]) {
      it(`should not warn when only ${Object.keys(args)[0]} is given`, async function () {
        const warn = sandbox.stub(driver.log, 'warn');
        await execute('mobile: scrollToPage', {elementId: 'el1', ...args});
        assert.equal(warn.called, false);
      });
    }
  });
});

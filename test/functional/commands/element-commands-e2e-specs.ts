import assert from 'node:assert/strict';
import {describe, it, before, after, beforeEach} from 'node:test';

import {DOMParser} from '@xmldom/xmldom';
import type {Browser} from 'webdriverio';
import xpath from 'xpath';

import {APIDEMO_CAPS} from '../desired.js';
import {goToHome} from '../helpers/device.js';
import {initSession, deleteSession, E2E_TEST_TIMEOUT} from '../helpers/session.js';

// The simple commands share one session, as every session start costs a server launch
describe('basic commands', {timeout: E2E_TEST_TIMEOUT}, function () {
  let driver: Browser;

  before(async function () {
    driver = await initSession(APIDEMO_CAPS);
  });
  after(async function () {
    await deleteSession();
  });
  beforeEach(async function () {
    await goToHome(driver);
  });

  it('should get an element attribute and reject an unknown one', async function () {
    const el = await driver.$("//*[@text='Animation']");
    assert.strictEqual(await el.getAttribute('content-desc'), 'Animation');
    assert.strictEqual(await el.getAttribute('text'), 'Animation');
    await assert.rejects(el.getAttribute('some-fake-property'), /Attribute name should be one of/);
  });

  it('should get the page source as parsable XML', async function () {
    const sourceXML = await driver.getPageSource();
    const doc = new DOMParser().parseFromString(sourceXML, 'application/xml');
    assert.ok((xpath.select('//*', doc as unknown as Node) as Node[]).length > 0);
  });

  it('should insert text only into the focused editor with mobile: type', async function () {
    await assert.rejects(driver.execute('mobile: type', {text: 'hello'}), /focused element/);
    await driver.$('~App').click();
    await driver.$('~Activity').click();
    await driver.$('~Custom Title').click();
    const el = await driver.$(await driver.findElement('class name', 'android.widget.EditText'));
    await el.click();
    await driver.elementClear(el.elementId);
    await el.click();
    assert.equal(await driver.execute('mobile: type', {text: 'hello'}), true);
    assert.equal(await driver.execute('mobile: type', {text: ''}), false);
    assert.equal(await driver.execute('mobile: type', {text: 'テスト🎯'}), true);
    assert.equal(await el.getText(), 'helloテスト🎯');
  });

  it('should set value and replace it', async function () {
    await driver.$('~App').click();
    await driver.$('~Activity').click();
    await driver.$('~Custom Title').click();

    const el = await driver.$(await driver.findElement('class name', 'android.widget.EditText'));
    await driver.elementSendKeys(await el.elementId, 'hello');
    assert.strictEqual(await el.getText(), 'Left is besthello');
    await el.setValue('テスト');
    assert.strictEqual(await el.getText(), 'テスト');
  });

  it('should get the rect of the window and of an element', async function () {
    const win = await driver.getWindowRect();
    assert.ok(win.width > 0 && win.height > 0);
    assert.deepStrictEqual([win.x, win.y], [0, 0]);

    const el = await driver.$('~App');
    const {width, height, x, y} = await driver.getElementRect(await el.elementId);
    assert.ok(width > 0 && height > 0);
    // The list item starts at the left edge, below the action bar
    assert.strictEqual(x, 0);
    assert.ok(y > 0);
  });

  it('should set and get clipboard', async function () {
    await driver.execute('mobile: setClipboard', {
      content: Buffer.from('Hello').toString('base64'),
      contentType: 'plaintext',
    } as any);
    const text = String(await driver.execute('mobile: getClipboard'));
    // Buffer.from() ignores the new line that old emulators append to the base64 string
    assert.strictEqual(Buffer.from(text, 'base64').toString(), 'Hello');
  });

  it('should set and get orientation', async function () {
    try {
      assert.strictEqual(await driver.getOrientation(), 'PORTRAIT');
      await driver.setOrientation('landscape');
      assert.strictEqual(await driver.getOrientation(), 'LANDSCAPE');
    } finally {
      await driver.setOrientation('PORTRAIT');
    }
    assert.strictEqual(await driver.getOrientation(), 'PORTRAIT');
  });
});

import assert from 'node:assert/strict';
import {after, before, beforeEach, describe, it} from 'node:test';

import {DOMParser} from '@xmldom/xmldom';
import {util} from 'appium/support.js';
import {retryInterval} from 'asyncbox';
import axios from 'axios';
import type {Browser} from 'webdriverio';
import xpath from 'xpath';

import {getComposeCaps} from '../desired.js';
import {initSession, deleteSession, HOST, PORT, E2E_TEST_TIMEOUT} from '../helpers/session.js';

describe('Jetpack Compose', {timeout: E2E_TEST_TIMEOUT}, function () {
  let driver: Browser;
  let keyId = 0;
  const dialogMessage = '=Congratulations! You just clicked the text successfully';

  before(async function () {
    driver = await initSession(await getComposeCaps());
  });

  after(async function () {
    await deleteSession();
  });

  beforeEach(async function () {
    // Recreate the activity to clear dialogs, text and focus without restarting instrumentation.
    await driver.updateSettings({driver: 'espresso'});
    await driver.execute('mobile: shell', {
      command: 'am',
      args: ['start', '-W', '-n', 'io.appium.composeplayground/.MainActivity', '--activity-clear-top'],
    });
    await driver.$("//*[@text='Clickable Component']").waitForDisplayed({timeout: 15000});
  });

  async function openDemo(name: string) {
    await driver.$(`//*[@text='${name}']`).click();
    await driver.updateSettings({driver: 'compose'});
  }

  const typeEach = (text: string) =>
    driver.performActions([
      {
        type: 'key',
        id: `keyboard-${keyId++}`,
        actions: Array.from(text).flatMap((value) => [
          {type: 'keyDown', value},
          {type: 'keyUp', value},
        ]),
      },
    ]);

  const tapElement = (elementId: string) =>
    driver.performActions([
      {
        type: 'pointer',
        id: 'finger',
        parameters: {pointerType: 'touch'},
        actions: [
          {type: 'pointerMove', duration: 0, x: 0, y: 0, origin: {[util.W3C_WEB_ELEMENT_IDENTIFIER]: elementId}},
          {type: 'pointerDown', button: 0},
          {type: 'pause', duration: 50},
          {type: 'pointerUp', button: 0},
        ],
      },
    ]);

  const openTextInput = async () => {
    const windowRect = await driver.getWindowRect();
    await retryInterval(10, 10_000, async () => {
      await driver.performActions([
        {
          type: 'pointer',
          id: 'touch',
          parameters: {pointerType: 'touch'},
          actions: [
            {
              type: 'pointerMove',
              duration: 50,
              x: windowRect.width / 2.0,
              y: windowRect.height / 2.0,
              origin: 'viewport',
            },
            {type: 'pointerDown', button: 0},
            {type: 'pause', duration: 500},
            {
              type: 'pointerMove',
              duration: 500,
              x: windowRect.width / 2.0,
              y: windowRect.height / 8.0,
              origin: 'viewport',
            },
            {type: 'pointerUp', button: 0},
          ],
        },
      ]);
      const el = await driver.$("//*[@text='Text Input Components']");
      await driver.elementClick(el.elementId);
    });
    await driver.updateSettings({driver: 'compose'});
    return await driver.$(await driver.findElement('tag name', 'text_input'));
  };

  // Focuses the field without a pointer tap. The IME may drop the first key event after the focus change
  // (seen on CI), so type a marker key until the field accepts it before typing the real sequence.
  const focusTextInput = async (textInput: Awaited<ReturnType<typeof openTextInput>>) => {
    await driver.elementSendKeys(textInput.elementId, '!');
    await retryInterval(5, 1000, async () => {
      await typeEach('#');
      assert.ok((await textInput.getText()).includes('#'));
    });
  };

  it('should find a node by tag, description and text and open the dialog', async function () {
    await openDemo('Clickable Component');

    const tagged = await driver.$(await driver.findElement('tag name', 'lol'));
    assert.strictEqual(await driver.isElementDisplayed(tagged.elementId), true);

    const elementWithDescription = await driver.$('~desc');
    assert.strictEqual(await elementWithDescription.getText(), 'Click to see dialog');
    assert.strictEqual(await driver.isElementDisplayed(elementWithDescription.elementId), true);

    const clickableText = await driver.$('=Click to see dialog');
    await clickableText.click();

    await driver.$(dialogMessage).waitForExist({timeout: 5000});
    assert.deepStrictEqual(await driver.getSettings(), {
      driver: 'compose',
      elementsCacheOverflowPolicy: 'truncate',
    });
  });

  it('should find a child by XPath', async function () {
    await openDemo('Clickable Component');

    const child = await driver.$("//*[@view-tag='lol']//*[@content-desc='desc']");
    assert.strictEqual(await child.getText(), 'Click to see dialog');
  });

  it('should find both matching carousel entries', async function () {
    await openDemo('Horizontal Carousel');

    const matches = await driver.$$('=Grace Hopper');
    assert.strictEqual(matches.length, 2);
    assert.strictEqual(await matches[0].getText(), 'Grace Hopper');
  });

  it('should read Compose node attributes', async function () {
    await openDemo('Clickable Component');
    const taggedElement = await driver.$('<lol>');
    assert.strictEqual(await taggedElement.getAttribute('view-tag'), 'lol');

    const clickable = await driver.$("//*[@text='Click to see dialog']");
    assert.strictEqual(await clickable.getAttribute('text'), 'Click to see dialog');
    assert.strictEqual(await clickable.getText(), 'Click to see dialog');
    assert.strictEqual(await clickable.getAttribute('selected'), 'false');
    assert.strictEqual(await clickable.isSelected(), false);
    assert.strictEqual(await clickable.isDisplayed(), true);
    assert.strictEqual(await clickable.getAttribute('class'), 'Text');
    assert.strictEqual(await clickable.getAttribute('clickable'), 'false');
    assert.strictEqual(await clickable.getAttribute('enabled'), 'true');
    assert.strictEqual(await clickable.isEnabled(), true);
    assert.strictEqual(await clickable.getAttribute('focused'), 'false');
  });

  it('should expose the displayed text in the Compose page source', async function () {
    await openDemo('Display Text');
    const xml = await driver.getPageSource();
    const doc = new DOMParser().parseFromString(xml, 'application/xml');
    assert.ok(xpath.select1('//*[@text="Hello from Jetpack Compose"]', doc as unknown as Node));
  });

  it('should insert text into a focused Compose field with mobile: type', async function () {
    const field = await openTextInput();
    await driver.elementSendKeys(field.elementId, '!');
    assert.equal(await driver.execute('mobile: type', {text: 'テスト🎯'}), true);
    assert.equal(await driver.execute('mobile: type', {text: 0}), true);
    assert.equal(await field.getText(), 'Enter your text here!テスト🎯0');
  });

  it('should append, replace and clear text in a Compose field', async function () {
    const field = await openTextInput();
    assert.strictEqual(await field.getText(), 'Enter your text here');
    await driver.elementSendKeys(field.elementId, 'hello');
    assert.strictEqual(await field.getText(), 'Enter your text herehello');
    await field.setValue('テスト');
    assert.strictEqual(await field.getText(), 'テスト');
    await field.clearValue();
    assert.strictEqual(await field.getText(), '');
  });

  it('should tap a compose element using the element origin', async function () {
    await openDemo('Clickable Component');

    const clickable = await driver.$('=Click to see dialog');
    await tapElement(clickable.elementId);

    await driver.$(dialogMessage).waitForExist({timeout: 5000});
  });

  it('uses the new Compose origin after scrolling the carousel in the same command', async function () {
    await openDemo('Horizontal Carousel');
    const [first, second] = await driver.$$('=Grace Hopper');
    const card = await driver.getElementRect(first.elementId);
    const back = await driver.getElementRect((await driver.$('=Back')).elementId);
    const {width} = await driver.getWindowRect();
    const y = card.y + Math.floor(card.height / 2);

    // At the end of the row, the second card mirrors the first card's starting position.
    // A cached center would put the tap to the right of Back, leaving the carousel open.
    const secondCenterX = width - (card.x + Math.floor(card.width / 2));
    await driver.performActions([
      {
        type: 'pointer',
        id: 'finger',
        parameters: {pointerType: 'touch'},
        actions: [
          {type: 'pointerMove', origin: 'viewport', x: Math.floor(width * 0.95), y, duration: 0},
          {type: 'pointerDown', button: 0},
          {type: 'pointerMove', origin: 'viewport', x: Math.floor(width * 0.05), y, duration: 400},
          {type: 'pointerUp', button: 0},
          {
            type: 'pointerMove',
            origin: {[util.W3C_WEB_ELEMENT_IDENTIFIER]: second.elementId},
            x: back.x + Math.floor(back.width / 2) - secondCenterX,
            y: back.y + Math.floor(back.height / 2) - y,
            duration: 0,
          },
          {type: 'pointerDown', button: 0},
          {type: 'pointerUp', button: 0},
        ],
      },
    ]);

    await driver.updateSettings({driver: 'espresso'});
    await driver.$("//*[@text='Clickable Component']").waitForDisplayed({timeout: 5000});
  });

  it('rejects a Compose origin removed by an earlier tick in the same command', async function () {
    await openDemo('Clickable Component');
    await driver.$('=Click to see dialog').click();
    const ok = await driver.$('=OK');
    await ok.waitForExist({timeout: 5000});
    const move = {
      type: 'pointerMove',
      x: 0,
      y: 0,
      duration: 0,
      origin: {[util.W3C_WEB_ELEMENT_IDENTIFIER]: ok.elementId},
    };
    await assert.rejects(
      axios.post(`http://${HOST}:${PORT}/session/${driver.sessionId}/actions`, {
        actions: [
          {
            type: 'pointer',
            id: 'dialog',
            parameters: {pointerType: 'touch'},
            actions: [
              move,
              {type: 'pointerDown', button: 0},
              {type: 'pointerUp', button: 0},
              {type: 'pause', duration: 500},
              move,
            ],
          },
        ],
      }),
      (err: unknown) => axios.isAxiosError(err) && err.response?.data.value.error === 'stale element reference',
    );
    await driver.$(dialogMessage).waitForExist({reverse: true, timeout: 5000});
  });

  it('should tap an Espresso view using the element origin in compose mode', async function () {
    const el = await driver.$("//*[@text='Clickable Component']");
    const elementId = el.elementId;
    await driver.updateSettings({driver: 'compose'});

    await tapElement(elementId);

    await driver.$('=Click to see dialog').waitForExist({timeout: 5000});
  });

  it('should type ASCII and non-ASCII keys into the focused text field', async function () {
    const textInput = await openTextInput();
    await focusTextInput(textInput);

    await typeEach('ab');
    await typeEach('Привіт');
    await typeEach('c');

    // The IME may move the caret or replace its composing word, so only check the typed run
    assert.ok((await textInput.getText()).includes('abПривітc'));
  });

  it('should type into the focused text field using the legacy keys endpoint', async function () {
    const textInput = await openTextInput();
    await focusTextInput(textInput);

    const {status} = await axios.post(`http://${HOST}:${PORT}/session/${driver.sessionId}/keys`, {
      value: ['a', 'Ж', 'b'],
    });
    assert.strictEqual(status, 200);

    assert.ok((await textInput.getText()).includes('aЖb'));
  });

  it('should keep Compose usable after tapping a text field', async function () {
    const textInput = await openTextInput();

    await tapElement(textInput.elementId);
    await typeEach('ab');

    // The caret position and IME timing vary per device, so only check the original text survived
    assert.strictEqual((await textInput.getText()).replace(/[ab]/g, ''), 'Enter your text here');
  });
});

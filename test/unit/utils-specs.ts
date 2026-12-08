import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import path from 'node:path';
import {describe, it} from 'node:test';
import {fileURLToPath} from 'node:url';

import {escapeRegExp, getPackageInfo, isEmptyValue, isPlainObject, qualifyActivityName} from '../../lib/utils/index.js';

const ROOT_MANIFEST = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../../package.json');

describe('utils', function () {
  describe('qualifyActivityName', function () {
    for (const [activity, pkg, expected] of [
      ['MainActivity', 'io.appium.app', 'io.appium.app.MainActivity'],
      ['.MainActivity', 'io.appium.app', 'io.appium.app.MainActivity'],
      ['io.appium.other.MainActivity', 'io.appium.app', 'io.appium.other.MainActivity'],
      ['Main*', 'io.appium.app', 'Main*'],
      ['MainActivity', 'io.appium.*', 'MainActivity'],
      ['MainActivity', '', 'MainActivity'],
      ['', 'io.appium.app', ''],
    ]) {
      it(`should qualify '${activity}' of '${pkg}' as '${expected}'`, function () {
        assert.equal(qualifyActivityName(activity, pkg), expected);
      });
    }
  });

  describe('isPlainObject', function () {
    it('should accept object literals and objects without a prototype', function () {
      assert.equal(isPlainObject({}), true);
      assert.equal(isPlainObject({a: 1}), true);
      assert.equal(isPlainObject(Object.create(null)), true);
    });

    it('should reject other values', function () {
      for (const value of [null, undefined, 'str', 1, [], new Map(), new Date(), Buffer.from(''), () => {}]) {
        assert.equal(isPlainObject(value), false, String(value));
      }
      class Foo {}
      assert.equal(isPlainObject(new Foo()), false);
    });
  });

  describe('isEmptyValue', function () {
    it('should treat nullish values and empty containers as empty', function () {
      for (const value of [null, undefined, '', [], {}, Buffer.alloc(0), new Map(), new Set()]) {
        assert.equal(isEmptyValue(value), true, String(value));
      }
    });

    it('should treat non-empty containers as not empty', function () {
      for (const value of ['a', [0], {a: undefined}, Buffer.from('a'), new Map([[1, 1]]), new Set([1])]) {
        assert.equal(isEmptyValue(value), false, String(value));
      }
    });

    // isEmptyValue replaced lodash `_.isEmpty` in #1160 and keeps its result for primitives
    it('should treat primitives as empty like lodash isEmpty', function () {
      for (const value of [0, 1, true, false, Symbol('x')]) {
        assert.equal(isEmptyValue(value), true, String(value));
      }
    });
  });

  describe('escapeRegExp', function () {
    it('should escape every special character', function () {
      const special = '.*+?^${}()|[]\\';
      assert.equal(escapeRegExp(special), '\\.\\*\\+\\?\\^\\$\\{\\}\\(\\)\\|\\[\\]\\\\');
      assert.equal(new RegExp(`^${escapeRegExp(special)}$`).test(special), true);
    });

    it('should leave other characters untouched', function () {
      assert.equal(escapeRegExp('https://example.com/a-b_c'), 'https://example\\.com/a-b_c');
    });
  });

  describe('getPackageInfo', function () {
    it('should find the manifest of this module', async function () {
      const {manifestPath, manifestPayload} = await getPackageInfo();
      assert.equal(path.resolve(manifestPath), ROOT_MANIFEST);
      assert.deepEqual(manifestPayload, JSON.parse(await readFile(ROOT_MANIFEST, 'utf8')));
    });
  });
});

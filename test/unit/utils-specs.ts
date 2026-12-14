import assert from 'node:assert/strict';
import nodeFs from 'node:fs';
import {readFile} from 'node:fs/promises';
import path from 'node:path';
import {afterEach, describe, it} from 'node:test';
import {setImmediate as setImmediatePromise} from 'node:timers/promises';
import {fileURLToPath} from 'node:url';

import {fs} from 'appium/support.js';
import sinon from 'sinon';

import {escapeRegExp, getPackageInfo, isEmptyValue, isPlainObject, qualifyActivityName} from '../../lib/utils/index.js';
import type * as PackageModule from '../../lib/utils/package.js';
import {getPackageRoot} from '../helpers.js';

const ROOT_MANIFEST = path.join(getPackageRoot(), 'package.json');
const PACKAGE_MODULE_URL = new URL('../../lib/utils/package.js', import.meta.url).href;
// The first two folders that are searched for a manifest: the folder of the package module and its parent
const PACKAGE_MODULE_DIR = path.dirname(fileURLToPath(PACKAGE_MODULE_URL));
const UTILS_MANIFEST = path.join(PACKAGE_MODULE_DIR, 'package.json');
const LIB_MANIFEST = path.join(path.dirname(PACKAGE_MODULE_DIR), 'package.json');
const FOREIGN_MANIFEST = JSON.stringify({name: 'some-other-module'});
const OWN_MANIFEST = JSON.stringify({name: 'appium-espresso-driver'});
// More folders than any real path has, so a walk that does not stop at the root fails fast
const MAX_WALK_STEPS = 100;

const sandbox = sinon.createSandbox();
let packageModuleInstance = 0;

/**
 * Imports a separate instance of the package module, so the module-level cache
 * of the found manifest does not leak between the tests.
 */
async function importPackageModule(): Promise<typeof PackageModule> {
  return await import(`${PACKAGE_MODULE_URL}?instance=${++packageModuleInstance}`);
}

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
    afterEach(function () {
      sandbox.restore();
    });

    it('should find the manifest of this module', async function () {
      const {manifestPath, manifestPayload} = await getPackageInfo();
      assert.equal(manifestPayload.name, 'appium-espresso-driver');
      assert.equal(path.resolve(manifestPath), ROOT_MANIFEST);
      assert.deepEqual(manifestPayload, JSON.parse(await readFile(ROOT_MANIFEST, 'utf8')));
    });

    it('should skip a manifest of another module and an unparsable manifest on the way up', async function () {
      const {getPackageInfo: getInfo} = await importPackageModule();
      const exists = sandbox.stub(fs, 'exists').callThrough();
      exists.withArgs(UTILS_MANIFEST).resolves(true);
      exists.withArgs(LIB_MANIFEST).resolves(true);
      const readManifest = sandbox.stub(fs, 'readFile').callThrough();
      readManifest.withArgs(UTILS_MANIFEST, 'utf8').resolves(FOREIGN_MANIFEST);
      readManifest.withArgs(LIB_MANIFEST, 'utf8').resolves('{not json');

      const {manifestPath, manifestPayload} = await getInfo();

      assert.equal(path.resolve(manifestPath), ROOT_MANIFEST);
      assert.deepEqual(manifestPayload, JSON.parse(await readFile(ROOT_MANIFEST, 'utf8')));
      assert.ok(readManifest.calledWith(UTILS_MANIFEST, 'utf8'));
      assert.ok(readManifest.calledWith(LIB_MANIFEST, 'utf8'));
    });

    it(
      'should reject when only manifests of other modules are found up to the filesystem root',
      {timeout: 10000},
      async function () {
        const {getPackageInfo: getInfo} = await importPackageModule();
        // Settle on the next macrotask, so the test timeout can still fire if the walk never stops
        sandbox.stub(fs, 'exists').callsFake(async () => await setImmediatePromise(true));
        sandbox.stub(fs, 'readFile').resolves(FOREIGN_MANIFEST);

        await assert.rejects(getInfo(), /appium-espresso-driver/);
      },
    );

    it('should return the cached manifest on the next call without reading the filesystem', async function () {
      const {getPackageInfo: getInfo} = await importPackageModule();
      const first = await getInfo();
      const exists = sandbox.stub(fs, 'exists').resolves(false);

      assert.equal(await getInfo(), first);
      assert.equal(exists.callCount, 0);
    });
  });

  describe('getPackageInfoSync', function () {
    afterEach(function () {
      sandbox.restore();
    });

    it('should find the manifest of this module', async function () {
      const {getPackageInfoSync} = await importPackageModule();

      const {manifestPath, manifestPayload} = getPackageInfoSync();

      assert.equal(manifestPayload.name, 'appium-espresso-driver');
      assert.equal(path.resolve(manifestPath), ROOT_MANIFEST);
      assert.deepEqual(manifestPayload, JSON.parse(await readFile(ROOT_MANIFEST, 'utf8')));
    });

    it('should skip a manifest of another module and an unparsable manifest on the way up', async function () {
      const {getPackageInfoSync} = await importPackageModule();
      const existsSync = sandbox.stub(nodeFs, 'existsSync').callThrough();
      existsSync.withArgs(UTILS_MANIFEST).returns(true);
      existsSync.withArgs(LIB_MANIFEST).returns(true);
      // Typed loosely: sinon types the arguments by the last overload of readFileSync, which does not take an encoding string
      const readFileSync: sinon.SinonStub = sandbox.stub(nodeFs, 'readFileSync').callThrough();
      readFileSync.withArgs(UTILS_MANIFEST, 'utf8').returns(FOREIGN_MANIFEST);
      readFileSync.withArgs(LIB_MANIFEST, 'utf8').returns('{not json');

      const {manifestPath, manifestPayload} = getPackageInfoSync();

      assert.equal(path.resolve(manifestPath), ROOT_MANIFEST);
      assert.deepEqual(manifestPayload, JSON.parse(await readFile(ROOT_MANIFEST, 'utf8')));
      assert.ok(readFileSync.calledWith(UTILS_MANIFEST, 'utf8'));
      assert.ok(readFileSync.calledWith(LIB_MANIFEST, 'utf8'));
    });

    it('should throw when only manifests of other modules are found up to the filesystem root', async function () {
      const {getPackageInfoSync} = await importPackageModule();
      const existsSync = sandbox.stub(nodeFs, 'existsSync').returns(true);
      // The walk is synchronous, so no test timeout can stop it if it never reaches the root,
      // and it swallows errors thrown by the stubs. End such a walk with a matching manifest instead.
      sandbox
        .stub(nodeFs, 'readFileSync')
        .callsFake(() => (existsSync.callCount > MAX_WALK_STEPS ? OWN_MANIFEST : FOREIGN_MANIFEST));

      assert.throws(
        () => getPackageInfoSync(),
        /appium-espresso-driver/,
        'the walk did not stop at the filesystem root',
      );
    });

    it('should return the manifest cached by getPackageInfo without reading the filesystem', async function () {
      const {getPackageInfo: getInfo, getPackageInfoSync} = await importPackageModule();
      const cached = await getInfo();
      const existsSync = sandbox.stub(nodeFs, 'existsSync').returns(false);

      assert.equal(getPackageInfoSync(), cached);
      assert.equal(existsSync.callCount, 0);
    });
  });
});

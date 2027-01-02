import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import path from 'node:path';
import {describe, it} from 'node:test';
import {fileURLToPath} from 'node:url';

import type {Constraints} from '@appium/types';
import {validateCaps} from 'appium/driver.js';

import {ESPRESSO_CONSTRAINTS} from '../../lib/capabilities/constraints.js';
import {HINTS, findHints, withHints} from '../../lib/commands/server/hints.js';

const DOCS_PAGE = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  '../../../docs/troubleshooting/class-conflicts.md',
);

// The suggested value is the rest of the line: the end of a hint or of a line in the docs
const BUILD_CONFIG_CAP = /"appium:espressoBuildConfig": (.+)$/m;

/**
 * Validates the `appium:espressoBuildConfig` capability suggested in the given text
 * against the driver constraints and returns the parsed build configuration.
 */
function parseSuggestedBuildConfig(text: string): unknown {
  const match = BUILD_CONFIG_CAP.exec(text);
  assert.ok(match, `No appium:espressoBuildConfig capability found in: ${text}`);
  const espressoBuildConfig = JSON.parse(match[1]);
  validateCaps<Constraints>({platformName: 'Android', espressoBuildConfig}, ESPRESSO_CONSTRAINTS);
  return JSON.parse(espressoBuildConfig);
}

describe('hints', function () {
  it('should recognize the relocation failures', function () {
    const crash =
      'java.lang.IllegalAccessError: Method ' +
      "'void io.appium.espressoserver.shaded.androidx.test.runner.Foo.bar()' is inaccessible to class " +
      'androidx.test.runner.AndroidJUnitRunner';
    assert.match(findHints(crash)[0], /shadeServer/);
    assert.match(
      findHints('IllegalStateException: ViewTreeLifecycleOwner not found from ComposeView')[0],
      /shadeServer/,
    );
    assert.deepEqual(findHints('The ViewTreeLifecycleOwner is set'), []);
    assert.match(findHints('Exception handler was not found via a ServiceLoader')[0], /shadeServer/);
    assert.match(
      findHints(
        'androidx.startup.StartupException: java.lang.ClassCastException: ' +
          'io.appium.Foo cannot be cast to androidx.startup.Initializer',
      )[0],
      /shadeServer/,
    );
  });

  it('should recognize the Compose version mismatch', function () {
    const [hint] = findHints(
      'java.lang.NoSuchMethodError: No static method foo() in class Landroidx/compose/ui/Foo; (androidx.compose.ui.Foo)',
    );
    assert.match(hint, /composeVersion/);
    assert.equal(
      findHints('java.lang.NoClassDefFoundError: Failed resolution of: Landroidx/compose/runtime/Composer;').length,
      1,
    );
  });

  it('should not find hints for unrelated failures', function () {
    assert.deepEqual(findHints('java.lang.NullPointerException at io.appium.Foo'), []);
  });

  it('should not duplicate hints', function () {
    assert.equal(
      findHints(
        'Exception handler was not found via a ServiceLoader\nException handler was not found via a ServiceLoader',
      ).length,
      1,
    );
  });

  it('should append the hints to the message', function () {
    assert.equal(withHints('message', 'nothing'), 'message');
    const result = withHints('message', 'Exception handler was not found via a ServiceLoader');
    assert.ok(result.startsWith('message\nHint: '));
    assert.ok(result.includes('/troubleshooting/class-conflicts/#service-loader'));
  });

  for (const {anchor, hint} of HINTS.filter(({hint}) => hint.includes('appium:espressoBuildConfig'))) {
    it(`should suggest a stringified espressoBuildConfig that disables shadeServer in the ${anchor} hint`, function () {
      assert.deepEqual(parseSuggestedBuildConfig(hint), {shadeServer: false});
    });
  }

  it('should show a stringified espressoBuildConfig that disables shadeServer in the docs', async function () {
    const docs = await readFile(DOCS_PAGE, 'utf8');
    assert.deepEqual(parseSuggestedBuildConfig(docs), {shadeServer: false});
  });

  it('should have a row in the docs for every hint', async function () {
    const docs = await readFile(DOCS_PAGE, 'utf8');
    for (const {anchor} of HINTS) {
      assert.ok(docs.includes(`<a id="${anchor}"></a>`), `${anchor} is not documented`);
    }
    const anchors = HINTS.map(({anchor}) => anchor);
    assert.equal(new Set(anchors).size, anchors.length);
  });
});

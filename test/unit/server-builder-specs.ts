import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {describe, it} from 'node:test';

import {logger, system} from 'appium/support.js';

import {GRADLE_URL_TEMPLATE, VERSION_KEYS, updateDependencyLines} from '../../lib/commands/server/builder.js';
import {ServerBuilder} from '../../lib/commands/server/index.js';

const log = logger.getLogger('Espresso');

describe('server-builder', function () {
  describe('getCommand', function () {
    const expectedCmd = system.isWindows() ? 'gradlew.bat' : '/path/to/project/gradlew';

    it('should not pass properties when no versions are specified', function () {
      const expected = {cmd: expectedCmd, args: ['app:assembleAndroidTest'], env: {}};
      assert.deepStrictEqual((new ServerBuilder(log, {serverPath: '/path/to/project'}) as any).getCommand(), expected);
    });

    it('should pass only specified versions as properties and pass them correctly', function () {
      const expected = {
        cmd: expectedCmd,
        args: ['app:assembleAndroidTest'],
        env: {ORG_GRADLE_PROJECT_appiumAndroidGradlePlugin: '1.2.3'},
      };
      const serverBuilder = new ServerBuilder(log, {
        buildConfiguration: {
          toolsVersions: {
            androidGradlePlugin: '1.2.3',
          },
        },
        serverPath: '/path/to/project',
      });
      assert.deepStrictEqual((serverBuilder as any).getCommand(), expected);
    });

    it('should skip unknown version keys', function () {
      const unknownKey = 'unknown_key';
      assert.ok(!(VERSION_KEYS as readonly string[]).includes(unknownKey));

      const expected = {cmd: expectedCmd, args: ['app:assembleAndroidTest'], env: {}};
      const serverBuilder = new ServerBuilder(log, {
        buildConfiguration: {
          toolsVersions: {
            [unknownKey]: '1.2.3',
          },
        },
        serverPath: '/path/to/project',
      });
      assert.deepStrictEqual((serverBuilder as any).getCommand(), expected);
    });

    it('should not pass gradle_version as property', function () {
      const expected = {cmd: expectedCmd, args: ['app:assembleAndroidTest'], env: {}};
      const serverBuilder = new ServerBuilder(log, {
        buildConfiguration: {
          toolsVersions: {
            gradle_version: '1.2.3',
          },
        },
        serverPath: '/path/to/project',
      });
      assert.deepStrictEqual((serverBuilder as any).getCommand(), expected);
    });

    it('should pass appiumComposeSupport=false when composeSupport is false', function () {
      const expected = {
        cmd: expectedCmd,
        args: ['app:assembleAndroidTest'],
        env: {ORG_GRADLE_PROJECT_appiumComposeSupport: 'false'},
      };
      const serverBuilder = new ServerBuilder(log, {
        buildConfiguration: {
          composeSupport: false,
        },
        serverPath: '/path/to/project',
      });
      assert.deepStrictEqual((serverBuilder as any).getCommand(), expected);
    });

    it('should not pass compose support property when composeSupport is true or omitted', function () {
      const expected = {cmd: expectedCmd, args: ['app:assembleAndroidTest'], env: {}};
      assert.deepStrictEqual(
        (
          new ServerBuilder(log, {
            buildConfiguration: {composeSupport: true},
            serverPath: '/path/to/project',
          }) as any
        ).getCommand(),
        expected,
      );
      assert.deepStrictEqual((new ServerBuilder(log, {serverPath: '/path/to/project'}) as any).getCommand(), expected);
    });
  });

  describe('project properties', function () {
    it('should keep signing and package values out of the command line', function () {
      const signingConfig = {
        zipAlign: true,
        keystoreFile: '/path/to/my keystore',
        keystorePassword: 'pa&ss|word',
        keyAlias: 'alias',
        keyPassword: '%PATH%',
      };
      const serverBuilder = new ServerBuilder(log, {
        serverPath: '/path/to/project',
        testAppPackage: 'com.example&calc',
        signingConfig,
        buildConfiguration: {shadeServer: false},
      });
      const {args, env} = (serverBuilder as any).getCommand();

      assert.deepStrictEqual(args, ['app:assembleAndroidTest']);
      assert.deepStrictEqual(env, {
        ORG_GRADLE_PROJECT_appiumZipAlign: 'true',
        ORG_GRADLE_PROJECT_appiumKeystoreFile: signingConfig.keystoreFile,
        ORG_GRADLE_PROJECT_appiumKeystorePassword: signingConfig.keystorePassword,
        ORG_GRADLE_PROJECT_appiumKeyAlias: signingConfig.keyAlias,
        ORG_GRADLE_PROJECT_appiumKeyPassword: signingConfig.keyPassword,
        ORG_GRADLE_PROJECT_appiumTargetPackage: 'com.example&calc',
        ORG_GRADLE_PROJECT_appiumShadeServer: 'false',
      });
    });
  });

  describe('shadeServer', function () {
    const expectedCmd = system.isWindows() ? 'gradlew.bat' : '/path/to/project/gradlew';

    it('should pass appiumShadeServer=false when shadeServer is false', function () {
      const serverBuilder = new ServerBuilder(log, {
        buildConfiguration: {shadeServer: false},
        serverPath: '/path/to/project',
      });
      assert.deepStrictEqual((serverBuilder as any).getCommand(), {
        cmd: expectedCmd,
        args: ['app:assembleAndroidTest'],
        env: {ORG_GRADLE_PROJECT_appiumShadeServer: 'false'},
      });
    });

    it('should pass the user dependencies as shared coordinates without versions', function () {
      const serverBuilder = new ServerBuilder(log, {
        buildConfiguration: {
          additionalAppDependencies: ['androidx.core:core:1.2.0', 'com.google.code.gson:gson:2.8.0@jar'],
          additionalAndroidTestDependencies: ['androidx.core:core:1.2.0', 'org.junit:junit'],
        },
        serverPath: '/path/to/project',
      });
      assert.deepStrictEqual((serverBuilder as any).getCommand(), {
        cmd: expectedCmd,
        args: ['app:assembleAndroidTest'],
        env: {
          ORG_GRADLE_PROJECT_appiumSharedDependencies: 'androidx.core:core,com.google.code.gson:gson,org.junit:junit',
        },
      });
    });

    it('should not pass shared coordinates when shading is disabled', function () {
      const serverBuilder = new ServerBuilder(log, {
        buildConfiguration: {shadeServer: false, additionalAppDependencies: ['androidx.core:core:1.2.0']},
        serverPath: '/path/to/project',
      });
      assert.deepStrictEqual((serverBuilder as any).getCommand().env, {
        ORG_GRADLE_PROJECT_appiumShadeServer: 'false',
      });
    });
  });

  describe('setGradleWrapperVersion', function () {
    const serverPath = 'server';
    it('should restore the replaced URL in a later build without a version', async function () {
      const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), 'espresso-builder-'));
      try {
        const propertiesPath = path.join(tmpDir, 'gradle', 'wrapper', 'gradle-wrapper.properties');
        await fs.mkdir(path.dirname(propertiesPath), {recursive: true});
        const serverBuilder = new ServerBuilder(log, {serverPath: tmpDir}) as any;

        for (const eol of ['\n', '\r\n']) {
          const original = ['foo=1', 'distributionUrl=abc', 'bar=2', ''].join(eol);
          await fs.writeFile(propertiesPath, original);

          await serverBuilder.setGradleWrapperVersion('8.5');
          await serverBuilder.setGradleWrapperVersion('9.0');
          const updated = await fs.readFile(propertiesPath, 'utf8');
          assert.ok(updated.includes('gradle-9.0-all.zip'));
          assert.ok(!updated.includes('gradle-8.5-all.zip'));

          await serverBuilder.setGradleWrapperVersion(undefined);
          assert.strictEqual(await fs.readFile(propertiesPath, 'utf8'), original);
        }
      } finally {
        await fs.rm(tmpDir, {recursive: true, force: true});
      }
    });

    it('should reject a malformed version', async function () {
      const serverBuilder = new ServerBuilder(log, {serverPath});
      const versions = ['8.5\nfoo=bar', '8.5\n', '../8.5', '8.5 ', 'latest', ['8.5'], {}, true, false, 0, '', null];
      for (const version of versions) {
        await assert.rejects((serverBuilder as any).setGradleWrapperVersion(version), /Invalid Gradle version/);
      }
    });

    it('should set correct URL in gradle.properties', function () {
      const readFileResult = 'foo=1\ndistributionUrl=abc\nbar=2';
      const serverBuilder = new ServerBuilder(log, {serverPath});
      const actualFileContent = (serverBuilder as any).updateGradleDistUrl(readFileResult, '1.2.3');

      assert.strictEqual(
        actualFileContent,
        `foo=1\ndistributionUrl=${GRADLE_URL_TEMPLATE.replace('VERSION', '1.2.3')}\nbar=2`,
      );
      assert.ok(actualFileContent.includes('gradle-1.2.3-all.zip'));
    });

    it('should keep other lines not affected', function () {
      const readFileResult = 'foo=1\ndistributionUrl=abc\nbar=2';
      const serverBuilder = new ServerBuilder(log, {serverPath});
      const actualFileContent = (serverBuilder as any).updateGradleDistUrl(readFileResult, '1.2.3');

      assert.match(actualFileContent, /^foo=1$/m);
      assert.match(actualFileContent, /^bar=2$/m);
    });
  });

  describe('insertAdditionalDependencies', function () {
    const serverPath = 'server';
    it('should generate correct content and keep current indent in build.gradle.kts', function () {
      const gradleContent = `dependencies {
  ext.annotation_version = '1.1.0'

  implementation fileTree(dir: 'libs', include: ['*.jar'])

  // additionalAppDependencies placeholder (don't change or delete this line)

  testImplementation "org.powermock:powermock-api-mockito2:$mocklib_version"

  androidTestImplementation "org.jetbrains.kotlin:kotlin-reflect:$kotlin_version"

  // additionalAndroidTestDependencies placeholder (don't change or delete this line)
}`;
      const replacedContent = updateDependencyLines(gradleContent, 'additionalAppDependencies', [
        'a.b.c:1.2.3',
        'foo.bar.foobar:4.5.6',
      ]);
      assert.strictEqual(
        replacedContent,
        `dependencies {
  ext.annotation_version = '1.1.0'

  implementation fileTree(dir: 'libs', include: ['*.jar'])

  // additionalAppDependencies placeholder (don't change or delete this line)
  a.b.c:1.2.3
  foo.bar.foobar:4.5.6

  testImplementation "org.powermock:powermock-api-mockito2:$mocklib_version"

  androidTestImplementation "org.jetbrains.kotlin:kotlin-reflect:$kotlin_version"

  // additionalAndroidTestDependencies placeholder (don't change or delete this line)
}`,
      );

      const replacedContent2 = updateDependencyLines(replacedContent, 'additionalAndroidTestDependencies', [
        'a.b.c:1.2.3',
        'foo.bar.foobar:4.5.6',
      ]);
      assert.strictEqual(
        replacedContent2,
        `dependencies {
  ext.annotation_version = '1.1.0'

  implementation fileTree(dir: 'libs', include: ['*.jar'])

  // additionalAppDependencies placeholder (don't change or delete this line)
  a.b.c:1.2.3
  foo.bar.foobar:4.5.6

  testImplementation "org.powermock:powermock-api-mockito2:$mocklib_version"

  androidTestImplementation "org.jetbrains.kotlin:kotlin-reflect:$kotlin_version"

  // additionalAndroidTestDependencies placeholder (don't change or delete this line)
  a.b.c:1.2.3
  foo.bar.foobar:4.5.6
}`,
      );
    });

    it('should only accept dependency coordinate characters', async function () {
      const serverBuilder = new ServerBuilder(log, {serverPath});
      for (const dep of ['a:b:1");println("x', 'a:b:1\\', 'a:b:{1}', 'a:b:1;', 'a:b:1 ']) {
        (serverBuilder as any).additionalAndroidTestDependencies = [dep];
        await assert.rejects(
          (serverBuilder as any).insertAdditionalDependencies(),
          /Unsupported characters in additional dependency/,
        );
      }
    });

    it('should accept versions, ranges, classifiers and extensions', async function () {
      const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), 'espresso-builder-'));
      try {
        const buildPath = path.join(tmpDir, 'app', 'build.gradle.kts');
        await fs.mkdir(path.dirname(buildPath));
        await fs.writeFile(buildPath, '// additionalAndroidTestDependencies placeholder');
        await fs.mkdir(path.join(tmpDir, 'library'));
        await fs.writeFile(path.join(tmpDir, 'library', 'build.gradle.kts'), '');
        const deps = ['a.b:c-d_e:1.2.3-rc.1+5', 'a:b:[1.0,2.0)', 'a:b:1.+', 'a:b:1.7!!', 'a:b:1.0:sources@jar'];
        const serverBuilder = new ServerBuilder(log, {
          serverPath: tmpDir,
          buildConfiguration: {additionalAndroidTestDependencies: deps},
        });

        await (serverBuilder as any).insertAdditionalDependencies();

        const content = await fs.readFile(buildPath, 'utf8');
        for (const dep of deps) {
          assert.ok(content.includes(`androidTestImplementation("${dep}")`));
        }
      } finally {
        await fs.rm(tmpDir, {recursive: true, force: true});
      }
    });

    it('should add each list to the build script of its module', async function () {
      const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), 'espresso-builder-'));
      try {
        // Use the real scripts, so a moved placeholder is noticed
        const readBuildScript = async (root: string, module: string) =>
          await fs.readFile(path.join(root, module, 'build.gradle.kts'), 'utf8');
        const originals: Record<string, string> = {};
        for (const module of ['app', 'library']) {
          // A local build-espresso run leaves its dependencies in the repository scripts
          originals[module] = (await readBuildScript('espresso-server', module))
            .split('\n')
            .filter((line) => !line.includes('// added by the Espresso driver'))
            .join('\n');
          await fs.mkdir(path.join(tmpDir, module));
          await fs.writeFile(path.join(tmpDir, module, 'build.gradle.kts'), originals[module]);
        }
        const serverBuilder = new ServerBuilder(log, {
          serverPath: tmpDir,
          buildConfiguration: {
            additionalAppDependencies: ['a:app:1'],
            additionalAndroidTestDependencies: ['a:test:1'],
          },
        });

        await (serverBuilder as any).insertAdditionalDependencies();

        const appScript = await readBuildScript(tmpDir, 'app');
        const libraryScript = await readBuildScript(tmpDir, 'library');
        assert.ok(libraryScript.includes('api("a:app:1")'));
        assert.ok(appScript.includes('androidTestImplementation("a:test:1")'));
        assert.ok(!appScript.includes('a:app:1'));
        assert.ok(!libraryScript.includes('a:test:1'));

        // Another build in the same folder replaces the lines instead of adding to them
        await (serverBuilder as any).insertAdditionalDependencies();
        assert.strictEqual(await readBuildScript(tmpDir, 'app'), appScript);
        assert.strictEqual(await readBuildScript(tmpDir, 'library'), libraryScript);

        await (new ServerBuilder(log, {serverPath: tmpDir}) as any).insertAdditionalDependencies();
        for (const module of ['app', 'library']) {
          assert.strictEqual(await readBuildScript(tmpDir, module), originals[module]);
        }
      } finally {
        await fs.rm(tmpDir, {recursive: true, force: true});
      }
    });

    it('should fail if the placeholder is missing', async function () {
      const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), 'espresso-builder-'));
      try {
        await fs.mkdir(path.join(tmpDir, 'library'));
        await fs.writeFile(path.join(tmpDir, 'library', 'build.gradle.kts'), 'dependencies {}');
        const serverBuilder = new ServerBuilder(log, {
          serverPath: tmpDir,
          buildConfiguration: {additionalAppDependencies: ['a:app:1']},
        });

        await assert.rejects(
          (serverBuilder as any).insertAdditionalDependencies(),
          /Cannot find the 'additionalAppDependencies' placeholder/,
        );
      } finally {
        await fs.rm(tmpDir, {recursive: true, force: true});
      }
    });

    it('should throw on single quotes in additional dependencies', async function () {
      const serverBuilder = new ServerBuilder(log, {serverPath});
      (serverBuilder as any).additionalAppDependencies = ["foo.':1.2.3"];

      await assert.rejects(
        (serverBuilder as any).insertAdditionalDependencies(),
        /Unsupported characters in additional dependency/,
      );
    });

    it('should throw on dollar characters in additional dependencies', async function () {
      const serverBuilder = new ServerBuilder(log, {serverPath});
      (serverBuilder as any).additionalAndroidTestDependencies = ["foo.':1.2.3"];

      await assert.rejects(
        (serverBuilder as any).insertAdditionalDependencies(),
        /Unsupported characters in additional dependency/,
      );
    });

    it('should throw on new lines in additional dependencies', async function () {
      const serverBuilder = new ServerBuilder(log, {serverPath});
      (serverBuilder as any).additionalAppDependencies = ['foo.\n:1.2.3'];

      await assert.rejects(
        (serverBuilder as any).insertAdditionalDependencies(),
        /Unsupported characters in additional dependency/,
      );
    });
  });

  describe('showGradleLog', function () {
    function createLog() {
      const messages = {info: [] as string[], warn: [] as string[]};
      return {
        messages,
        log: {
          debug: () => {},
          info: (msg: string) => messages.info.push(msg),
          warn: (msg: string) => messages.warn.push(msg),
          errorWithException: (msg: string) => new Error(msg),
        } as any,
      };
    }

    async function withFakeGradle(exitCode: number, fn: (serverPath: string) => Promise<void>) {
      const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), 'espresso-builder-'));
      try {
        if (system.isWindows()) {
          await fs.writeFile(
            path.join(tmpDir, 'gradlew.bat'),
            `@echo off\r\necho gradle-out\r\necho gradle-err 1>&2\r\nexit /b ${exitCode}\r\n`,
          );
        } else {
          await fs.writeFile(
            path.join(tmpDir, 'gradlew'),
            `#!/bin/sh\necho gradle-out\necho gradle-err >&2\nexit ${exitCode}\n`,
            {mode: 0o755},
          );
        }
        await fn(tmpDir);
      } finally {
        await fs.rm(tmpDir, {recursive: true, force: true});
      }
    }

    it('should not log Gradle output when showGradleLog is false', async function () {
      await withFakeGradle(0, async (serverPath) => {
        const {log: quietLog, messages} = createLog();
        await (new ServerBuilder(quietLog, {serverPath, showGradleLog: false}) as any).runBuildProcess();
        assert.deepEqual(messages, {info: [], warn: []});
      });
    });

    it('should log Gradle output when showGradleLog is true', async function () {
      await withFakeGradle(0, async (serverPath) => {
        const {log: verboseLog, messages} = createLog();
        await (new ServerBuilder(verboseLog, {serverPath, showGradleLog: true}) as any).runBuildProcess();
        assert.ok(messages.info.some((msg) => msg.includes('gradle-out')));
        assert.ok(messages.warn.some((msg) => msg.includes('gradle-err')));
      });
    });

    it('should still report Gradle stderr on build failure when showGradleLog is false', async function () {
      await withFakeGradle(1, async (serverPath) => {
        const {log: quietLog, messages} = createLog();
        await assert.rejects(
          (new ServerBuilder(quietLog, {serverPath, showGradleLog: false}) as any).runBuildProcess(),
          /Gradle error message:[\s\S]*gradle-err/,
        );
        assert.deepEqual(messages, {info: [], warn: []});
      });
    });
  });
});

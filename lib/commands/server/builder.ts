import {EOL} from 'node:os';
import path from 'node:path';

import type {AppiumLogger} from '@appium/types';
import {fs, system} from 'appium/support.js';
import {SubProcess} from 'teen_process';

import {escapeRegExp} from '../../utils/index.js';

const GRADLE_VERSION_KEY = 'gradle';
const GRADLE_URL_PREFIX = 'distributionUrl=';
export const GRADLE_URL_TEMPLATE = 'https\\://services.gradle.org/distributions/gradle-VERSION-all.zip';
const DEPENDENCY_PROP_NAMES = ['additionalAppDependencies', 'additionalAndroidTestDependencies'] as const;
const GRADLE_VERSION_RE = /^\d+(\.\d+)*(-[\w.+-]+)?$/;
// The module holding the placeholder of each list
const DEPENDENCY_TARGETS = {
  additionalAppDependencies: {module: 'library', configuration: 'api'},
  additionalAndroidTestDependencies: {module: 'app', configuration: 'androidTestImplementation'},
} as const;
// Keeps the replaced URL line, so later builds in the same folder can restore it
const GRADLE_URL_BACKUP_PREFIX = '# replaced by the Espresso driver: ';
// Marks the inserted lines, so later builds in the same folder can drop them
const DEPENDENCY_MARKER = '// added by the Espresso driver';
// Characters of Maven coordinates and Gradle version ranges
const DEPENDENCY_RE = /^[\w.+:@!,()[\]-]*$/;
// Gradle reads project properties from environment variables having this prefix
const GRADLE_PROPERTY_ENV_PREFIX = 'ORG_GRADLE_PROJECT_';

export const VERSION_KEYS = [
  GRADLE_VERSION_KEY,
  'androidGradlePlugin',
  'compileSdk',
  'buildTools',
  'minSdk',
  'targetSdk',
  'kotlin',
  'sourceCompatibility',
  'targetCompatibility',
  'jvmTarget',
  'composeVersion',
  'espressoVersion',
  'annotationVersion',
] as const;

export interface ServerSigningConfig {
  zipAlign: boolean;
  keystoreFile: string;
  keystorePassword: string;
  keyAlias: string;
  keyPassword: string;
}

export interface BuildServerSigningConfigArgs {
  keystoreFile: string;
  keystorePassword: string;
  keyAlias: string;
  keyPassword: string;
}

export interface EspressoBuildConfiguration {
  toolsVersions?: Record<string, string>;
  /**
   * When false, the Espresso server is built without Jetpack Compose dependencies.
   * Defaults to true when omitted.
   */
  composeSupport?: boolean;
  /**
   * When false, the classes bundled with the Espresso server are not moved to a private package,
   * so they shadow the same classes of the application under test.
   * Defaults to true when omitted.
   */
  shadeServer?: boolean;
  additionalAppDependencies?: string[];
  additionalAndroidTestDependencies?: string[];
}

export interface ServerBuilderOptions {
  serverPath: string;
  showGradleLog?: boolean;
  buildConfiguration?: EspressoBuildConfiguration;
  testAppPackage?: string;
  signingConfig?: ServerSigningConfig | null;
}

export class ServerBuilder {
  private readonly log: AppiumLogger;
  private readonly serverPath: string;
  private readonly showGradleLog?: boolean;
  private readonly serverVersions: Partial<Record<(typeof VERSION_KEYS)[number], string>>;
  private readonly testAppPackage?: string;
  private readonly signingConfig?: ServerSigningConfig | null;
  private readonly additionalAppDependencies: string[] = [];
  private readonly additionalAndroidTestDependencies: string[] = [];
  private readonly composeSupport: boolean;
  private readonly shadeServer: boolean;

  constructor(log: AppiumLogger, args: ServerBuilderOptions) {
    this.log = log;
    this.serverPath = args.serverPath;
    this.showGradleLog = args.showGradleLog;

    const buildConfiguration = args.buildConfiguration || {};
    this.composeSupport = buildConfiguration.composeSupport !== false;
    this.shadeServer = buildConfiguration.shadeServer !== false;

    const versionConfiguration = buildConfiguration.toolsVersions || {};
    this.serverVersions = {} as Partial<Record<(typeof VERSION_KEYS)[number], string>>;
    for (const [key, value] of Object.entries(versionConfiguration)) {
      if (VERSION_KEYS.includes(key as (typeof VERSION_KEYS)[number])) {
        this.serverVersions[key as (typeof VERSION_KEYS)[number]] = value;
      } else {
        log.warn(`Got unexpected '${key}' in toolsVersion block of the build configuration`);
      }
    }

    this.testAppPackage = args.testAppPackage;
    this.signingConfig = args.signingConfig;

    for (const propName of DEPENDENCY_PROP_NAMES) {
      this[propName] = buildConfiguration[propName] || [];
    }
  }

  async build(): Promise<void> {
    await this.setGradleWrapperVersion(this.serverVersions[GRADLE_VERSION_KEY]);
    await this.insertAdditionalDependencies();

    await this.runBuildProcess();
  }

  private getCommand(): {cmd: string; args: string[]; env: Record<string, string>} {
    const cmd = system.isWindows() ? 'gradlew.bat' : path.resolve(this.serverPath, 'gradlew');
    // Never pass properties as arguments: cmd.exe would interpret their values on Windows
    const env = Object.fromEntries(
      Object.entries(this.getProjectProperties()).map(([key, value]) => [`${GRADLE_PROPERTY_ENV_PREFIX}${key}`, value]),
    );
    return {cmd, args: ['app:assembleAndroidTest'], env};
  }

  private getProjectProperties(): Record<string, string> {
    const properties: Record<string, string> = {};
    const addProperty = (key: string, value?: string | boolean) => {
      if (value) {
        properties[key] = String(value);
      }
    };
    const toPropertyName = (key: string) => `appium${key.charAt(0).toUpperCase()}${key.slice(1)}`;

    for (const key of VERSION_KEYS) {
      if (key !== GRADLE_VERSION_KEY) {
        addProperty(toPropertyName(key), this.serverVersions[key]);
      }
    }
    for (const [key, value] of Object.entries(this.signingConfig ?? {})) {
      addProperty(toPropertyName(key), String(value ?? ''));
    }
    addProperty('appiumTargetPackage', this.testAppPackage);
    if (!this.composeSupport) {
      addProperty('appiumComposeSupport', 'false');
    }
    if (!this.shadeServer) {
      addProperty('appiumShadeServer', 'false');
    } else {
      // The classes of these dependencies are not relocated, so they keep working as they do without shading
      addProperty('appiumSharedDependencies', this.getSharedDependencyCoordinates().join(','));
    }
    return properties;
  }

  /** `group:module` of the user declared dependencies, without versions */
  private getSharedDependencyCoordinates(): string[] {
    const coordinates = DEPENDENCY_PROP_NAMES.flatMap((propName) => this[propName])
      .map((dep) => dep.trim().match(/^([\w.-]+):([\w.-]+)/))
      .filter((match): match is RegExpMatchArray => match !== null)
      .map((match) => `${match[1]}:${match[2]}`);
    return [...new Set(coordinates)];
  }

  /** Applies the given version, or restores the URL replaced by a previous build */
  private async setGradleWrapperVersion(version?: string): Promise<void> {
    // The version becomes a part of the distribution URL in a properties file
    // The value comes from JSON, and `test` would stringify arrays and objects
    if (
      version !== undefined &&
      (!['string', 'number'].includes(typeof version) || Number(version) === 0 || !GRADLE_VERSION_RE.test(version))
    ) {
      throw new Error(`Invalid Gradle version in toolsVersions: ${JSON.stringify(version)}`);
    }
    const propertiesPath = path.resolve(this.serverPath, 'gradle', 'wrapper', 'gradle-wrapper.properties');
    const originalProperties = await fs.readFile(propertiesPath, 'utf8');
    let newProperties = restoreGradleDistUrl(originalProperties);
    if (version !== undefined) {
      const urlLineRe = new RegExp(`^${escapeRegExp(GRADLE_URL_PREFIX)}.+$`, 'm');
      const backedUpProperties = newProperties.replace(
        urlLineRe,
        (line) => `${GRADLE_URL_BACKUP_PREFIX}${line}\n${line}`,
      );
      newProperties = this.updateGradleDistUrl(backedUpProperties, version);
    }
    if (newProperties !== originalProperties) {
      await fs.writeFile(propertiesPath, newProperties, 'utf8');
    }
  }

  private updateGradleDistUrl(propertiesContent: string, version: string): string {
    return propertiesContent.replace(
      new RegExp(`^(${escapeRegExp(GRADLE_URL_PREFIX)}).+$`, 'gm'),
      `$1${GRADLE_URL_TEMPLATE.replace('VERSION', version)}`,
    );
  }

  private async insertAdditionalDependencies(): Promise<void> {
    for (const propName of DEPENDENCY_PROP_NAMES) {
      const deps = this[propName];
      if (!Array.isArray(deps)) {
        throw new Error(`'${propName}' must be an array`);
      }
      if (deps.filter((line) => line.trim()).length === 0) {
        continue;
      }

      for (const dep of deps) {
        // The value becomes a part of a Kotlin string literal in the build script
        if (!DEPENDENCY_RE.test(dep)) {
          throw new Error(`Unsupported characters in additional dependency: ${JSON.stringify(dep)}`);
        }
      }
    }

    for (const propName of DEPENDENCY_PROP_NAMES) {
      const {module, configuration} = DEPENDENCY_TARGETS[propName];
      const deps = this[propName].filter((line) => line.trim()).map((line) => `${configuration}("${line}")`);
      const buildPath = path.resolve(this.serverPath, module, 'build.gradle.kts');
      const content = await fs.readFile(buildPath, 'utf8');
      const cleanContent = content
        .split('\n')
        .filter((line) => !line.trimEnd().endsWith(DEPENDENCY_MARKER))
        .join('\n');

      let updatedContent = cleanContent;
      if (deps.length > 0) {
        const markedDeps = deps.map((dep) => `${dep} ${DEPENDENCY_MARKER}`);
        updatedContent = updateDependencyLines(cleanContent, propName, markedDeps);
        if (updatedContent === cleanContent) {
          throw new Error(`Cannot find the '${propName}' placeholder in '${buildPath}'`);
        }
        this.log.info(`Adding the following ${propName} to ${module}/build.gradle.kts: ${deps.join(', ')}`);
      }
      if (updatedContent !== content) {
        await fs.writeFile(buildPath, updatedContent, 'utf8');
      }
    }
  }

  private async runBuildProcess(): Promise<void> {
    const {cmd, args, env} = this.getCommand();
    this.log.debug(`Beginning build with command '${cmd} ${args.join(' ')}' in directory '${this.serverPath}'`);
    const printableEnv = Object.entries(env).map(
      ([key, value]) => `${key}=${key.endsWith('Password') ? '***' : value}`,
    );
    this.log.debug(`Gradle project properties: ${printableEnv.join(', ') || 'none'}`);
    const gradlebuild = new SubProcess(cmd, args, {
      cwd: this.serverPath,
      env: {...process.env, ...env},
      stdio: ['ignore', 'pipe', 'pipe'],
      // https://github.com/nodejs/node/issues/52572
      shell: system.isWindows(),
      windowsVerbatimArguments: true,
    });
    const gradleError: string[] = [];

    const logMsg = `Output from Gradle ${this.showGradleLog ? 'will' : 'will not'} be logged`;
    this.log.debug(`${logMsg}. To change this, use 'showGradleLog' desired capability`);
    gradlebuild.on('line-stderr', (line: string) => {
      if (this.showGradleLog) {
        this.log.warn(`[Gradle] ${line}`);
      }
      // Always collect stderr so a failed build can report the reason
      gradleError.push(line);
    });
    gradlebuild.on('line-stdout', (line: string) => {
      if (this.showGradleLog) {
        this.log.info(`[Gradle] ${line}`);
      }
    });

    try {
      await gradlebuild.start();
      await gradlebuild.join();
    } catch (err: any) {
      const msg = `Unable to build Espresso server - ${err.message}\nGradle error message:${EOL}${gradleError.join('\n')}`;
      throw this.log.errorWithException(msg);
    } finally {
      gradlebuild.removeAllListeners();
    }
  }
}

/**
 * Build keystore options for signing the built Espresso server test APK.
 *
 * @param args - Paths and credentials for the keystore used when signing.
 * @returns Configuration consumed by the Gradle signing step.
 */
export function buildServerSigningConfig(args: BuildServerSigningConfigArgs): ServerSigningConfig {
  return {
    zipAlign: true,
    keystoreFile: args.keystoreFile,
    keystorePassword: args.keystorePassword,
    keyAlias: args.keyAlias,
    keyPassword: args.keyPassword,
  };
}

/**
 * Insert Gradle dependency lines after a `// placeholder` marker in a Gradle file.
 *
 * @param originalContent - Full text of the Gradle configuration file.
 * @param dependencyPlaceholder - Placeholder comment label to find (e.g. from build.gradle).
 * @param dependencyLines - Dependency lines to insert (e.g. `implementation "..."`).
 * @returns Updated file content, or the original string if the placeholder is missing.
 */
export function updateDependencyLines(
  originalContent: string,
  dependencyPlaceholder: string,
  dependencyLines: string[],
): string {
  const configurationLines = originalContent.split('\n');
  const searchRe = new RegExp(`^\\s*//\\s*\\b${escapeRegExp(dependencyPlaceholder)}\\b`, 'm');
  const placeholderIndex = configurationLines.findIndex((line) => searchRe.test(line));
  if (placeholderIndex < 0) {
    return originalContent;
  }

  const placeholderLine = configurationLines[placeholderIndex];
  const indentLen = placeholderLine.length - placeholderLine.trimStart().length;
  configurationLines.splice(
    placeholderIndex + 1,
    0,
    ...dependencyLines.map((line) => `${' '.repeat(indentLen)}${line}`),
  );
  return configurationLines.join('\n');
}

function restoreGradleDistUrl(propertiesContent: string): string {
  const lines = propertiesContent.split('\n');
  const backup = lines.find((line) => line.startsWith(GRADLE_URL_BACKUP_PREFIX));
  if (!backup) {
    return propertiesContent;
  }

  const originalLine = backup.slice(GRADLE_URL_BACKUP_PREFIX.length).trimEnd();
  return lines
    .filter((line) => !line.startsWith(GRADLE_URL_BACKUP_PREFIX))
    .map((line) => (line.startsWith(GRADLE_URL_PREFIX) ? `${originalLine}${line.endsWith('\r') ? '\r' : ''}` : line))
    .join('\n');
}

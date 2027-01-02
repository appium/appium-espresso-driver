## [11.8.5](https://github.com/appium/appium-espresso-driver/compare/v11.8.4...v11.8.5) (2027-01-02)

### Bug Fixes

* resolve live Compose bounds at the pointer move tick ([#1326](https://github.com/appium/appium-espresso-driver/issues/1326)) ([bfc9bbd](https://github.com/appium/appium-espresso-driver/commit/bfc9bbd73873ee7cd5e76e4aae91728fab6cea86))

## [11.8.4](https://github.com/appium/appium-espresso-driver/compare/v11.8.3...v11.8.4) (2027-01-02)

### Bug Fixes

* sample pointer moves on the tick clock ([#1325](https://github.com/appium/appium-espresso-driver/issues/1325)) ([5409f81](https://github.com/appium/appium-espresso-driver/commit/5409f814fcf45f86b2bccc624d17ac5900494f1f))

## [11.8.3](https://github.com/appium/appium-espresso-driver/compare/v11.8.2...v11.8.3) (2027-01-01)

### Bug Fixes

* preserve contact properties and held buttons on touch sources ([#1324](https://github.com/appium/appium-espresso-driver/issues/1324)) ([0d1e598](https://github.com/appium/appium-espresso-driver/commit/0d1e5986ff315574c642320c05a2ac07e83fad19))

### Code Refactoring

* gather the capability definitions and checks in lib/capabilities ([#1334](https://github.com/appium/appium-espresso-driver/issues/1334)) ([282f821](https://github.com/appium/appium-espresso-driver/commit/282f8217a559ca1b9756f31453fe96e1f9e37cad))

## [11.8.2](https://github.com/appium/appium-espresso-driver/compare/v11.8.1...v11.8.2) (2027-01-01)

### Bug Fixes

* do not pull a running screen recording when the session ends ([#1333](https://github.com/appium/appium-espresso-driver/issues/1333)) ([a4bd3e3](https://github.com/appium/appium-espresso-driver/commit/a4bd3e3aeedc5452136b0be328aad0577fb55ded))

## [11.8.1](https://github.com/appium/appium-espresso-driver/compare/v11.8.0...v11.8.1) (2027-01-01)

### Bug Fixes

* retain W3C keyboard state across commands and isolate legacy keys ([#1323](https://github.com/appium/appium-espresso-driver/issues/1323)) ([d396c8b](https://github.com/appium/appium-espresso-driver/commit/d396c8bc9a82f8d847b36b5ee658e92d3295ee61))

## [11.8.0](https://github.com/appium/appium-espresso-driver/compare/v11.7.9...v11.8.0) (2026-12-31)

### Features

* add mobile: type for focused Android and Compose text fields ([#1331](https://github.com/appium/appium-espresso-driver/issues/1331)) ([9d93397](https://github.com/appium/appium-espresso-driver/commit/9d93397334838dd271722dc1ae6236df70640aa4))

### Bug Fixes

* scope touch state and input release to the Espresso session ([#1322](https://github.com/appium/appium-espresso-driver/issues/1322)) ([09fa02b](https://github.com/appium/appium-espresso-driver/commit/09fa02b2ff1591d97a38c39c63a5fa71417d1028))

## [11.7.9](https://github.com/appium/appium-espresso-driver/compare/v11.7.8...v11.7.9) (2026-12-30)

### Bug Fixes

* validate W3C action sequences before registering input sources ([#1321](https://github.com/appium/appium-espresso-driver/issues/1321)) ([b889f84](https://github.com/appium/appium-espresso-driver/commit/b889f84b247cb0fbc0704983408b02b54f1c0b6b))

## [11.7.8](https://github.com/appium/appium-espresso-driver/compare/v11.7.7...v11.7.8) (2026-12-30)

### Bug Fixes

* serialize session startup on the same Android device ([#1317](https://github.com/appium/appium-espresso-driver/issues/1317)) ([91b8fa6](https://github.com/appium/appium-espresso-driver/commit/91b8fa63b8e2600b3492aa3b7bf08d9e770d12f9))

## [11.7.7](https://github.com/appium/appium-espresso-driver/compare/v11.7.6...v11.7.7) (2026-12-30)

### Bug Fixes

* **server:** press and lift each finger of W3C actions separately ([#1310](https://github.com/appium/appium-espresso-driver/issues/1310)) ([c18e7a5](https://github.com/appium/appium-espresso-driver/commit/c18e7a5cc79239ad89ea58238460f6497d04e15c))

## [11.7.6](https://github.com/appium/appium-espresso-driver/compare/v11.7.5...v11.7.6) (2026-12-28)

### Bug Fixes

* copy the server project when a parent folder of the driver is named build ([#1313](https://github.com/appium/appium-espresso-driver/issues/1313)) ([67659e6](https://github.com/appium/appium-espresso-driver/commit/67659e6b67a2bfcf82fd91c3d2a31c91e37de7ca))

## [11.7.5](https://github.com/appium/appium-espresso-driver/compare/v11.7.4...v11.7.5) (2026-12-28)

### Bug Fixes

* reject falsy Gradle versions in toolsVersions ([#1316](https://github.com/appium/appium-espresso-driver/issues/1316)) ([716821d](https://github.com/appium/appium-espresso-driver/commit/716821d00a97760a99fa3d802206036e856201ea))

## [11.7.4](https://github.com/appium/appium-espresso-driver/compare/v11.7.3...v11.7.4) (2026-12-28)

### Bug Fixes

* include additionalAppDependencies in the server build and harden build inputs ([#1315](https://github.com/appium/appium-espresso-driver/issues/1315)) ([89688ab](https://github.com/appium/appium-espresso-driver/commit/89688ab146fc38d3c1a84bda526c130dfacdb392))

## [11.7.3](https://github.com/appium/appium-espresso-driver/compare/v11.7.2...v11.7.3) (2026-12-26)

### Bug Fixes

* preserve the first exception and deepest cause in startup diagnostics ([#1308](https://github.com/appium/appium-espresso-driver/issues/1308)) ([dee0488](https://github.com/appium/appium-espresso-driver/commit/dee0488832151db60d83d8ec4fdeb040822e977b))

## [11.7.2](https://github.com/appium/appium-espresso-driver/compare/v11.7.1...v11.7.2) (2026-12-25)

### Bug Fixes

* **server:** do not keep stale views alive through the elements cache ([#1305](https://github.com/appium/appium-espresso-driver/issues/1305)) ([97cd721](https://github.com/appium/appium-espresso-driver/commit/97cd7217c811c43a0881bd6261dd9f76c7ef12bc))

## [11.7.1](https://github.com/appium/appium-espresso-driver/compare/v11.7.0...v11.7.1) (2026-12-25)

### Bug Fixes

* find displays without identification data in mobile: screenshots ([#1309](https://github.com/appium/appium-espresso-driver/issues/1309)) ([27c0da6](https://github.com/appium/appium-espresso-driver/commit/27c0da634e9d1b1f016dd6220e16eaf4425aa2c7))

## [11.7.0](https://github.com/appium/appium-espresso-driver/compare/v11.6.2...v11.7.0) (2026-12-24)

### Features

* limit the time and memory of an XPath 2.0 query ([#1307](https://github.com/appium/appium-espresso-driver/issues/1307)) ([0125c41](https://github.com/appium/appium-espresso-driver/commit/0125c4132639a26eac27f0289ee6c2bea74f9c7e))

## [11.6.2](https://github.com/appium/appium-espresso-driver/compare/v11.6.1...v11.6.2) (2026-12-24)

### Bug Fixes

* include instrumentation output in server startup errors ([#1302](https://github.com/appium/appium-espresso-driver/issues/1302)) ([c6d2477](https://github.com/appium/appium-espresso-driver/commit/c6d24771bbb1628daaf2d12efa6dcee05e1057b6))

## [11.6.1](https://github.com/appium/appium-espresso-driver/compare/v11.6.0...v11.6.1) (2026-12-24)

### Bug Fixes

* check requested INTERNET permission before suggesting a manifest change ([#1306](https://github.com/appium/appium-espresso-driver/issues/1306)) ([3ca8797](https://github.com/appium/appium-espresso-driver/commit/3ca8797a9cdd0aedb9e83a046d01c353a3edb969))

## [11.6.0](https://github.com/appium/appium-espresso-driver/compare/v11.5.0...v11.6.0) (2026-12-24)

### Features

* add the elementsCacheOverflowPolicy setting ([#1301](https://github.com/appium/appium-espresso-driver/issues/1301)) ([b2e11c3](https://github.com/appium/appium-espresso-driver/commit/b2e11c3973673d42b63ab1471d4474fa7de2eeca))

## [11.5.0](https://github.com/appium/appium-espresso-driver/compare/v11.4.5...v11.5.0) (2026-12-23)

### Features

* log the running Espresso server version and package name ([#1303](https://github.com/appium/appium-espresso-driver/issues/1303)) ([879a20f](https://github.com/appium/appium-espresso-driver/commit/879a20f71f00caeb91fda494dd61bc665df14d8a))

## [11.4.5](https://github.com/appium/appium-espresso-driver/compare/v11.4.4...v11.4.5) (2026-12-22)

### Bug Fixes

* keep the first found elements cached when a lookup exceeds the cache limit ([#1298](https://github.com/appium/appium-espresso-driver/issues/1298)) ([ab25063](https://github.com/appium/appium-espresso-driver/commit/ab250637e94da441656403d2f05f328dde155fbc))

## [11.4.4](https://github.com/appium/appium-espresso-driver/compare/v11.4.3...v11.4.4) (2026-12-17)

### Bug Fixes

* **deps:** bump appium-adb to v18 and appium-android-driver to v17 ([#1293](https://github.com/appium/appium-espresso-driver/issues/1293)) ([0c999e9](https://github.com/appium/appium-espresso-driver/commit/0c999e9b52195ed401ad288589ae0a4ffaa72701))

## [11.4.3](https://github.com/appium/appium-espresso-driver/compare/v11.4.2...v11.4.3) (2026-12-12)

### Bug Fixes

* accept JSON numbers for integer and long intent extras ([#1279](https://github.com/appium/appium-espresso-driver/issues/1279)) ([662b2a1](https://github.com/appium/appium-espresso-driver/commit/662b2a1ea27d334f794f9715bca5b870a5d0c66b))

## [11.4.2](https://github.com/appium/appium-espresso-driver/compare/v11.4.1...v11.4.2) (2026-12-12)

### Bug Fixes

* suggest espressoBuildConfig as a JSON string in the shadeServer hints ([#1287](https://github.com/appium/appium-espresso-driver/issues/1287)) ([89795cd](https://github.com/appium/appium-espresso-driver/commit/89795cd24617cea9dd3afc68eb7773663d559b0a))

## [11.4.1](https://github.com/appium/appium-espresso-driver/compare/v11.4.0...v11.4.1) (2026-12-11)

### Miscellaneous Chores

* add an architecture model and baseline checked by archward ([#1286](https://github.com/appium/appium-espresso-driver/issues/1286)) ([35f5e30](https://github.com/appium/appium-espresso-driver/commit/35f5e3006734e52ffde7e6e77659f412f2e300c1))

## [11.4.0](https://github.com/appium/appium-espresso-driver/compare/v11.3.0...v11.4.0) (2026-12-11)

### Features

* stop requiring bundletool.jar for .aab files ([#1285](https://github.com/appium/appium-espresso-driver/issues/1285)) ([b580b27](https://github.com/appium/appium-espresso-driver/commit/b580b2791bd18a6d6a2429c457c4e2da7367db5a))

## [11.3.0](https://github.com/appium/appium-espresso-driver/compare/v11.2.2...v11.3.0) (2026-12-10)

### Features

* declare the BiDi events of the driver ([#1284](https://github.com/appium/appium-espresso-driver/issues/1284)) ([4460565](https://github.com/appium/appium-espresso-driver/commit/44605655db8002dbdf9cd3f8b60a884dd7e77ce3))

## [11.2.2](https://github.com/appium/appium-espresso-driver/compare/v11.2.1...v11.2.2) (2026-12-09)

### Bug Fixes

* **server:** press Enter instead of typing ENTER for the \uE007 key ([#1280](https://github.com/appium/appium-espresso-driver/issues/1280)) ([3730a5a](https://github.com/appium/appium-espresso-driver/commit/3730a5ac7eb980a879fa8ba7886efabb667389f8))

## [11.2.1](https://github.com/appium/appium-espresso-driver/compare/v11.2.0...v11.2.1) (2026-12-07)

### Bug Fixes

* pass foreground and user to mobile: startService in the declared order ([#1273](https://github.com/appium/appium-espresso-driver/issues/1273)) ([4800a23](https://github.com/appium/appium-espresso-driver/commit/4800a23629e132edbf2a833a3fff87f559435079))

## [11.2.0](https://github.com/appium/appium-espresso-driver/compare/v11.1.1...v11.2.0) (2026-12-06)

### Features

* support .apks packages in otherApps capability ([#1272](https://github.com/appium/appium-espresso-driver/issues/1272)) ([f34da6d](https://github.com/appium/appium-espresso-driver/commit/f34da6d8156acab94c172931fd8b56bd641b42cf))

## [11.1.1](https://github.com/appium/appium-espresso-driver/compare/v11.1.0...v11.1.1) (2026-12-06)

### Bug Fixes

* resolve Espresso server host via getAdbHost() ([#1270](https://github.com/appium/appium-espresso-driver/issues/1270)) ([6e7a3a4](https://github.com/appium/appium-espresso-driver/commit/6e7a3a49f4c846c3e9878106f38f108b2a689b6c))

## [11.1.0](https://github.com/appium/appium-espresso-driver/compare/v11.0.4...v11.1.0) (2026-12-05)

### Features

* add mobile: shake to emulate a device shake ([#1268](https://github.com/appium/appium-espresso-driver/issues/1268)) ([d55e616](https://github.com/appium/appium-espresso-driver/commit/d55e61678d4d1125bc4ae597cf86d8126cad8c33))

## [11.0.4](https://github.com/appium/appium-espresso-driver/compare/v11.0.3...v11.0.4) (2026-12-04)

### Miscellaneous Chores

* bump appium-android-driver to ^16.2.0 and document mobile: sensorGet ([#1269](https://github.com/appium/appium-espresso-driver/issues/1269)) ([3367ae6](https://github.com/appium/appium-espresso-driver/commit/3367ae63b1c0ff7f6ba10df690a3eb530c9a6a65))

## [11.0.3](https://github.com/appium/appium-espresso-driver/compare/v11.0.2...v11.0.3) (2026-12-02)

### Miscellaneous Chores

* bump appium-android-driver to ^16.1.9 and deprecate screen streaming docs ([#1267](https://github.com/appium/appium-espresso-driver/issues/1267)) ([d1f4545](https://github.com/appium/appium-espresso-driver/commit/d1f45456bf5d1517e038a4a4ef43b03f69830019))

## [11.0.2](https://github.com/appium/appium-espresso-driver/compare/v11.0.1...v11.0.2) (2026-11-27)

### Miscellaneous Chores

* bump @appium/types to v3 ([#1266](https://github.com/appium/appium-espresso-driver/issues/1266)) ([a67afbe](https://github.com/appium/appium-espresso-driver/commit/a67afbe3b95f889113d6bc7c50b132f2d571f72b))

## [11.0.1](https://github.com/appium/appium-espresso-driver/compare/v11.0.0...v11.0.1) (2026-11-25)

### Miscellaneous Chores

* replace commander with util.parseArgs ([#1265](https://github.com/appium/appium-espresso-driver/issues/1265)) ([0f64a6d](https://github.com/appium/appium-espresso-driver/commit/0f64a6d74ee828a87b916ef4b14a9f45ab260410))

## [11.0.0](https://github.com/appium/appium-espresso-driver/compare/v10.4.0...v11.0.0) (2026-11-22)

### ⚠ BREAKING CHANGES

* ChromeDriver and Microsoft Edge WebDriver executables are verified against a
SHA-256 allowlist before they are run. Custom or unlisted executables are rejected unless the
chromedriver_allow_any_executable server feature is enabled.

### Features

* bump appium-android-driver and appium-chromedriver with ChromeDriver executable verification ([#1264](https://github.com/appium/appium-espresso-driver/issues/1264)) ([8a76690](https://github.com/appium/appium-espresso-driver/commit/8a76690a0c0a62879de5d74696f440727497b3e9))

## [10.4.0](https://github.com/appium/appium-espresso-driver/compare/v10.3.0...v10.4.0) (2026-11-21)

### Features

* add handling for new rotation/orientation/context routes ([#1263](https://github.com/appium/appium-espresso-driver/issues/1263)) ([c1845f2](https://github.com/appium/appium-espresso-driver/commit/c1845f226aec0d1f803f82b1ae5d4a9d8c6c552a))

### Code Refactoring

* simplify diagnose-app now that the server is shaded ([#1260](https://github.com/appium/appium-espresso-driver/issues/1260)) ([9b02e13](https://github.com/appium/appium-espresso-driver/commit/9b02e133ee6eaed95a7a1426fae206370af667e3))

## [10.3.0](https://github.com/appium/appium-espresso-driver/compare/v10.2.1...v10.3.0) (2026-11-18)

### Features

* shade the Espresso server dependencies ([#1258](https://github.com/appium/appium-espresso-driver/issues/1258)) ([dcd7cc4](https://github.com/appium/appium-espresso-driver/commit/dcd7cc4382d2a8a7e8c139fa28303d47f4a7d8aa))

## [10.2.1](https://github.com/appium/appium-espresso-driver/compare/v10.2.0...v10.2.1) (2026-11-16)

### Miscellaneous Chores

* **deps:** bump asyncbox from 6.6.1 to 7.0.0 ([#1259](https://github.com/appium/appium-espresso-driver/issues/1259)) ([16f870e](https://github.com/appium/appium-espresso-driver/commit/16f870e93dcb9c9cc65a7eddf5a9611587349812))

## [10.2.0](https://github.com/appium/appium-espresso-driver/compare/v10.1.0...v10.2.0) (2026-11-15)

### Features

* support XPath 2.0 in the xpath locator strategy ([#1254](https://github.com/appium/appium-espresso-driver/issues/1254)) ([c72c168](https://github.com/appium/appium-espresso-driver/commit/c72c168fcfc14702fc475fa46d0e38cee0a79b74))

## [10.1.0](https://github.com/appium/appium-espresso-driver/compare/v10.0.3...v10.1.0) (2026-11-15)

### Features

* expose media streaming over BiDi ([#1255](https://github.com/appium/appium-espresso-driver/issues/1255)) ([8baa430](https://github.com/appium/appium-espresso-driver/commit/8baa430830c8d7a6c7f693393a44743cf9d1bfae))

## [10.0.3](https://github.com/appium/appium-espresso-driver/compare/v10.0.2...v10.0.3) (2026-11-13)

### Miscellaneous Chores

* **deps:** bump commander from 14.0.3 to 15.1.0 ([#1249](https://github.com/appium/appium-espresso-driver/issues/1249)) ([8a276be](https://github.com/appium/appium-espresso-driver/commit/8a276be3b5e49187b9822a7e64d4977c17798bbe))

### Code Refactoring

* use port helpers from appium/support instead of portscanner ([#1253](https://github.com/appium/appium-espresso-driver/issues/1253)) ([7484327](https://github.com/appium/appium-espresso-driver/commit/74843274783279cfe227d80e9d38eed34e885e97))

## [10.0.2](https://github.com/appium/appium-espresso-driver/compare/v10.0.1...v10.0.2) (2026-11-13)

### Miscellaneous Chores

* **deps:** bump appium to 4.0.0-beta.8 ([#1252](https://github.com/appium/appium-espresso-driver/issues/1252)) ([74a04cc](https://github.com/appium/appium-espresso-driver/commit/74a04cc20e019b884495f1675d0b6241bc640b47))

## [10.0.1](https://github.com/appium/appium-espresso-driver/compare/v10.0.0...v10.0.1) (2026-11-11)

### Miscellaneous Chores

* **deps:** bump appium-adb, appium-android-driver, io.appium.settings and appium-chromedriver ([#1251](https://github.com/appium/appium-espresso-driver/issues/1251)) ([3b956b0](https://github.com/appium/appium-espresso-driver/commit/3b956b09a1bbcf79957f0e30304fec95122c5007))

## [10.0.0](https://github.com/appium/appium-espresso-driver/compare/v9.3.13...v10.0.0) (2026-11-08)

### ⚠ BREAKING CHANGES

* Requires Appium ^4.0.0-beta.6 (peer dependency). The driver is no longer compatible with Appium 3.
* Drops Node 20. The minimum is now ^22.22.2 || ^24.15.0 || >=26.0.0, matching Appium 4's own engine range.
* APPIUM_PREFER_SYSTEM_UNZIP is no longer recognized. @appium/support's zip.extractAllTo dropped the useSystemUnzip option, so the variable has no effect. Removed from the code and from docs/reference/env-vars.md.
* Driver API: createSession now takes a single w3cCapabilities argument and the driverData getter is removed, following the Appium 4 base driver. This only matters to anyone subclassing EspressoDriver.
* No default export. The package now only has the named EspressoDriver export, so import EspressoDriver from 'appium-espresso-driver' must become import {EspressoDriver} from 'appium-espresso-driver'. Appium itself is not affected, as it loads the class via mainClass.

### Features

* target Appium 4 beta ([#1248](https://github.com/appium/appium-espresso-driver/issues/1248)) ([20a1492](https://github.com/appium/appium-espresso-driver/commit/20a1492825b4d8789ec61efc593ec71e8b5202b4))

## [9.3.13](https://github.com/appium/appium-espresso-driver/compare/v9.3.12...v9.3.13) (2026-11-04)

### Bug Fixes

* **server:** make W3C actions work in compose mode ([#1241](https://github.com/appium/appium-espresso-driver/issues/1241)) ([c8a6e59](https://github.com/appium/appium-espresso-driver/commit/c8a6e599a286214ef792a7d09f3ec58cf1a94ecf))

## [9.3.12](https://github.com/appium/appium-espresso-driver/compare/v9.3.11...v9.3.12) (2026-11-03)

### Bug Fixes

* **server:** make the compose-off server build start on a device ([#1242](https://github.com/appium/appium-espresso-driver/issues/1242)) ([1c40633](https://github.com/appium/appium-espresso-driver/commit/1c406335fc696024d6183ef505253196b1e5f2ea))

## [9.3.11](https://github.com/appium/appium-espresso-driver/compare/v9.3.10...v9.3.11) (2026-11-02)

### Bug Fixes

* **server:** support non-ASCII characters in W3C key actions ([#1240](https://github.com/appium/appium-espresso-driver/issues/1240)) ([d7af08c](https://github.com/appium/appium-espresso-driver/commit/d7af08c1bc71ed1a0c95d41dd27535d277989b1b))

## [9.3.10](https://github.com/appium/appium-espresso-driver/compare/v9.3.9...v9.3.10) (2026-10-28)

### Bug Fixes

* preserve Kotlin default values during Gson deserialization ([#1235](https://github.com/appium/appium-espresso-driver/issues/1235)) ([b781a12](https://github.com/appium/appium-espresso-driver/commit/b781a12c3883d70ff1ed85e42fa9db053ea4933f))

## [9.3.9](https://github.com/appium/appium-espresso-driver/compare/v9.3.8...v9.3.9) (2026-10-28)

### Bug Fixes

* retry transient espresso build folder cleanup failures ([#1237](https://github.com/appium/appium-espresso-driver/issues/1237)) ([2cedb97](https://github.com/appium/appium-espresso-driver/commit/2cedb97897dd16b04d097622da21f754a782e608))

## [9.3.8](https://github.com/appium/appium-espresso-driver/compare/v9.3.7...v9.3.8) (2026-10-23)

### Miscellaneous Chores

* use AsyncLock from asyncbox instead of async-lock ([#1234](https://github.com/appium/appium-espresso-driver/issues/1234)) ([2901a8f](https://github.com/appium/appium-espresso-driver/commit/2901a8f05e95cd80297afc2ffe1c899c8ba07aa3))

## [9.3.7](https://github.com/appium/appium-espresso-driver/compare/v9.3.6...v9.3.7) (2026-10-18)

### Bug Fixes

* point test apps and docs to the appium-android monorepo ([#1231](https://github.com/appium/appium-espresso-driver/issues/1231)) ([8070a99](https://github.com/appium/appium-espresso-driver/commit/8070a990e319dfb53c7abf8ee5452cdd60bca38a))

## [9.3.6](https://github.com/appium/appium-espresso-driver/compare/v9.3.5...v9.3.6) (2026-09-21)

### Bug Fixes

* use correct locatorStrategies ([#1227](https://github.com/appium/appium-espresso-driver/issues/1227)) ([4f66f0c](https://github.com/appium/appium-espresso-driver/commit/4f66f0cdc1c107cd6d025c8262bbf78037bc052e))

## [9.3.5](https://github.com/appium/appium-espresso-driver/compare/v9.3.4...v9.3.5) (2026-09-21)

### Miscellaneous Chores

* **deps:** bump androidGradlePlugin in /espresso-server ([#1225](https://github.com/appium/appium-espresso-driver/issues/1225)) ([5aebf43](https://github.com/appium/appium-espresso-driver/commit/5aebf4320a60c31d2dafe10b97ce308c01081eef))
* **deps:** bump gradle-wrapper from 9.6.1 to 9.7.1 in /espresso-server ([#1224](https://github.com/appium/appium-espresso-driver/issues/1224)) ([f1c46a9](https://github.com/appium/appium-espresso-driver/commit/f1c46a9f94a01d28880524b2f1a2b4c646c21c0d))
* **deps:** bump org.robolectric:robolectric in /espresso-server ([#1226](https://github.com/appium/appium-espresso-driver/issues/1226)) ([905447a](https://github.com/appium/appium-espresso-driver/commit/905447a70effd16952551f20cb17bce45cd9c5fd))

## [9.3.4](https://github.com/appium/appium-espresso-driver/compare/v9.3.3...v9.3.4) (2026-09-18)

### Miscellaneous Chores

* **deps:** bump kotlin from 2.4.10 to 2.4.20 in /espresso-server ([#1223](https://github.com/appium/appium-espresso-driver/issues/1223)) ([4f6c3fa](https://github.com/appium/appium-espresso-driver/commit/4f6c3faa9d871ac0e9e2b420cb4503fd0e4b6c1a))

## [9.3.3](https://github.com/appium/appium-espresso-driver/compare/v9.3.2...v9.3.3) (2026-09-10)

### Miscellaneous Chores

* **ci:** publish via bundled dependencies instead of npm-shrinkwrap ([#1222](https://github.com/appium/appium-espresso-driver/issues/1222)) ([a20a50b](https://github.com/appium/appium-espresso-driver/commit/a20a50bc927464fe0350cf59addd5d10e40a62bb))

### Code Refactoring

* stop relying on the deprecated BaseDriver.getSession ([#1221](https://github.com/appium/appium-espresso-driver/issues/1221)) ([2111d1a](https://github.com/appium/appium-espresso-driver/commit/2111d1a8511934133f4acec20721bdbedd81f50e))

## [9.3.2](https://github.com/appium/appium-espresso-driver/compare/v9.3.1...v9.3.2) (2026-09-01)

### Bug Fixes

* do not build espresso server on npm install ([#1220](https://github.com/appium/appium-espresso-driver/issues/1220)) ([3b35ec3](https://github.com/appium/appium-espresso-driver/commit/3b35ec3e71807ca2f130955958f5ced43466f3b0))

## [9.3.1](https://github.com/appium/appium-espresso-driver/compare/v9.3.0...v9.3.1) (2026-09-01)

### Miscellaneous Chores

* bump support & other deps ([#1219](https://github.com/appium/appium-espresso-driver/issues/1219)) ([8367768](https://github.com/appium/appium-espresso-driver/commit/83677685b1e2ecc76b599c03567947d6a705b4b8))

## [9.3.0](https://github.com/appium/appium-espresso-driver/compare/v9.2.0...v9.3.0) (2026-08-26)

### Features

* add missing support for mobile: screenshots method ([#1214](https://github.com/appium/appium-espresso-driver/issues/1214)) ([abd8d61](https://github.com/appium/appium-espresso-driver/commit/abd8d61c309033a28e1ce7e7f0ab60d339e7a986))

## [9.2.0](https://github.com/appium/appium-espresso-driver/compare/v9.1.0...v9.2.0) (2026-08-22)

### Features

* add missing support for otherApps capability ([#1213](https://github.com/appium/appium-espresso-driver/issues/1213)) ([cb5c1d7](https://github.com/appium/appium-espresso-driver/commit/cb5c1d773dc4ad1927c2dffbb754ba63e19f8fe0))

## [9.1.0](https://github.com/appium/appium-espresso-driver/compare/v9.0.7...v9.1.0) (2026-08-21)

### Features

* add missing support for gpsEnabled capability ([#1212](https://github.com/appium/appium-espresso-driver/issues/1212)) ([c4747ab](https://github.com/appium/appium-espresso-driver/commit/c4747ab56b87e4d4cef5019df8e020a729b8bb29))

## [9.0.7](https://github.com/appium/appium-espresso-driver/compare/v9.0.6...v9.0.7) (2026-08-12)

### Miscellaneous Chores

* rename safe occurrences of JWProxy ([#1210](https://github.com/appium/appium-espresso-driver/issues/1210)) ([dafbe7f](https://github.com/appium/appium-espresso-driver/commit/dafbe7f7a2c44a1c3efbd7ebbb760d83d98d0faf))

## [9.0.6](https://github.com/appium/appium-espresso-driver/compare/v9.0.5...v9.0.6) (2026-07-29)

### Miscellaneous Chores

* Drop chai ([#1208](https://github.com/appium/appium-espresso-driver/issues/1208)) ([428fd22](https://github.com/appium/appium-espresso-driver/commit/428fd22cac103a73198d923b7307f280cb3e0306))

## [9.0.5](https://github.com/appium/appium-espresso-driver/compare/v9.0.4...v9.0.5) (2026-07-28)

### Miscellaneous Chores

* Integrate oxc and release configs ([#1207](https://github.com/appium/appium-espresso-driver/issues/1207)) ([272a442](https://github.com/appium/appium-espresso-driver/commit/272a4423b5e2256e00e4ef5848c768322187310a))

## [9.0.4](https://github.com/appium/appium-espresso-driver/compare/v9.0.3...v9.0.4) (2026-07-23)

### Miscellaneous Chores

* **deps:** bump androidGradlePlugin in /espresso-server ([#1203](https://github.com/appium/appium-espresso-driver/issues/1203)) ([62834f8](https://github.com/appium/appium-espresso-driver/commit/62834f81d0b5f27b47f2d2a2945026dcd4ecbdc8))

## [9.0.3](https://github.com/appium/appium-espresso-driver/compare/v9.0.2...v9.0.3) (2026-07-23)

### Miscellaneous Chores

* Change Dependabot commit message prefix to 'chore' ([57c0b04](https://github.com/appium/appium-espresso-driver/commit/57c0b04dc98f59686fb76ef6c232b679c0059672))

## [9.0.2](https://github.com/appium/appium-espresso-driver/compare/v9.0.1...v9.0.2) (2026-07-22)

### Miscellaneous Chores

* Bump appium-android-driver ([#1200](https://github.com/appium/appium-espresso-driver/issues/1200)) ([b40e59a](https://github.com/appium/appium-espresso-driver/commit/b40e59a37fe132ddea7ff2ed8ed7d4526dbcbdf7))

## [9.0.1](https://github.com/appium/appium-espresso-driver/compare/v9.0.0...v9.0.1) (2026-07-01)

### Miscellaneous Chores

* downgrade conventional-changelog-conventionalcommits to v9 ([#1188](https://github.com/appium/appium-espresso-driver/issues/1188)) ([869b6ab](https://github.com/appium/appium-espresso-driver/commit/869b6ab7533a26c892f1379140625378675ee8ab))

## [9.0.0](https://github.com/appium/appium-espresso-driver/compare/v8.6.2...v9.0.0) (2026-06-22)

### ⚠ BREAKING CHANGES

* This package now publishes as ESM only. CommonJS require('appium-espresso-driver') consumers must migrate to ESM import.

### Features

* Migrate package to ESM ([#1183](https://github.com/appium/appium-espresso-driver/issues/1183)) ([983ee70](https://github.com/appium/appium-espresso-driver/commit/983ee70ed4662b586c9b80e09d1d7aff4a8cdb5f))

## [8.6.2](https://github.com/appium/appium-espresso-driver/compare/v8.6.1...v8.6.2) (2026-06-19)

### Miscellaneous Chores

* **deps-dev:** bump @types/node from 25.9.4 to 26.0.0 ([#1181](https://github.com/appium/appium-espresso-driver/issues/1181)) ([357ec3c](https://github.com/appium/appium-espresso-driver/commit/357ec3cbf5ec36b93b777e027230c23a5ba0c193))
* **deps:** bump gradle-wrapper from 9.5.1 to 9.6.0 in /espresso-server ([#1182](https://github.com/appium/appium-espresso-driver/issues/1182)) ([b28e5d5](https://github.com/appium/appium-espresso-driver/commit/b28e5d597b37c2705fa5228adfaf883dc4c1020f))

## [8.6.1](https://github.com/appium/appium-espresso-driver/compare/v8.6.0...v8.6.1) (2026-06-19)

### Miscellaneous Chores

* **deps:** bump composeUiTest in /espresso-server ([#1179](https://github.com/appium/appium-espresso-driver/issues/1179)) ([931be2d](https://github.com/appium/appium-espresso-driver/commit/931be2de4873b81dcee5771a98a0bbbaec179ae6))

## [8.6.0](https://github.com/appium/appium-espresso-driver/compare/v8.5.6...v8.6.0) (2026-05-24)

### Features

* Add a script for app diagnosis ([#1175](https://github.com/appium/appium-espresso-driver/issues/1175)) ([c2b48e8](https://github.com/appium/appium-espresso-driver/commit/c2b48e828d8595c90cba4e5222e21485f99b686d))

## [8.5.6](https://github.com/appium/appium-espresso-driver/compare/v8.5.5...v8.5.6) (2026-05-23)

### Miscellaneous Chores

* **deps:** bump composeUiTest from 1.1.1 to 1.11.2 in /espresso-server ([#1170](https://github.com/appium/appium-espresso-driver/issues/1170)) ([417a42a](https://github.com/appium/appium-espresso-driver/commit/417a42a05e1dedcef3c56babd0ca21d492da0b38))

## [8.5.5](https://github.com/appium/appium-espresso-driver/compare/v8.5.4...v8.5.5) (2026-05-23)

### Miscellaneous Chores

* **deps:** bump androidx.test.uiautomator:uiautomator ([#1173](https://github.com/appium/appium-espresso-driver/issues/1173)) ([9981439](https://github.com/appium/appium-espresso-driver/commit/99814395985774912efb8b07b83fa3969cca488d))
* **deps:** bump com.google.code.gson:gson in /espresso-server ([#1171](https://github.com/appium/appium-espresso-driver/issues/1171)) ([87f3a11](https://github.com/appium/appium-espresso-driver/commit/87f3a1133cb45141268b517b9ca91d563b550ca9))

## [8.5.4](https://github.com/appium/appium-espresso-driver/compare/v8.5.3...v8.5.4) (2026-05-23)

### Miscellaneous Chores

* **deps:** bump androidxTest from 1.5.0 to 1.7.0 in /espresso-server ([#1167](https://github.com/appium/appium-espresso-driver/issues/1167)) ([d22a5f9](https://github.com/appium/appium-espresso-driver/commit/d22a5f95ef702900fdf4e104d9169611acebc906))
* **deps:** bump espresso from 3.5.1 to 3.7.0 in /espresso-server ([#1172](https://github.com/appium/appium-espresso-driver/issues/1172)) ([b4a0b8b](https://github.com/appium/appium-espresso-driver/commit/b4a0b8b062aff1f146b2dcaefbd6b22dd0a74332))

## [8.5.3](https://github.com/appium/appium-espresso-driver/compare/v8.5.2...v8.5.3) (2026-05-23)

### Miscellaneous Chores

* **deps:** bump androidx.annotation:annotation in /espresso-server ([#1169](https://github.com/appium/appium-espresso-driver/issues/1169)) ([6e32876](https://github.com/appium/appium-espresso-driver/commit/6e3287673525f791bd6b135fb6ccb5c96afd5dea))
* **deps:** bump kotlin from 2.3.20 to 2.3.21 in /espresso-server ([#1166](https://github.com/appium/appium-espresso-driver/issues/1166)) ([40ea9e1](https://github.com/appium/appium-espresso-driver/commit/40ea9e15fda07fe7ffc37615999fdac00594031d))
* **deps:** bump org.robolectric:robolectric in /espresso-server ([#1168](https://github.com/appium/appium-espresso-driver/issues/1168)) ([0aeb67a](https://github.com/appium/appium-espresso-driver/commit/0aeb67a2f060fa67254af9a3c427a7260aabc661))

## [8.5.2](https://github.com/appium/appium-espresso-driver/compare/v8.5.1...v8.5.2) (2026-05-23)

### Bug Fixes

* Kotlin dependencies resolution by dependabot ([#1165](https://github.com/appium/appium-espresso-driver/issues/1165)) ([b109b3d](https://github.com/appium/appium-espresso-driver/commit/b109b3d3bcf7b533adcb94331aeb4e4cd01d9621))

## [8.5.1](https://github.com/appium/appium-espresso-driver/compare/v8.5.0...v8.5.1) (2026-05-21)

### Miscellaneous Chores

* Bump appium-adb to version 15 ([#1164](https://github.com/appium/appium-espresso-driver/issues/1164)) ([1b3215b](https://github.com/appium/appium-espresso-driver/commit/1b3215b567b789acb0c822080b3daac821d0192d))

## [8.5.0](https://github.com/appium/appium-espresso-driver/compare/v8.4.1...v8.5.0) (2026-05-20)

### Features

* Refactor driver methods into focused domain modules ([#1162](https://github.com/appium/appium-espresso-driver/issues/1162)) ([aa74a0d](https://github.com/appium/appium-espresso-driver/commit/aa74a0d06b181472387bfd42c3a32f23b5f68988))

## [8.4.1](https://github.com/appium/appium-espresso-driver/compare/v8.4.0...v8.4.1) (2026-05-12)

### Miscellaneous Chores

* **deps:** bump gradle-wrapper from 9.5.0 to 9.5.1 in /espresso-server ([#1161](https://github.com/appium/appium-espresso-driver/issues/1161)) ([b6e0cfb](https://github.com/appium/appium-espresso-driver/commit/b6e0cfbf0c0daff6aa89ccc3a5c472ed79b94106))

## [8.4.0](https://github.com/appium/appium-espresso-driver/compare/v8.3.1...v8.4.0) (2026-05-12)

### Features

* Ditch lodash ([#1160](https://github.com/appium/appium-espresso-driver/issues/1160)) ([1c3d3b4](https://github.com/appium/appium-espresso-driver/commit/1c3d3b48acb132cc06965188b92ae39b310a4c58))

## [8.3.1](https://github.com/appium/appium-espresso-driver/compare/v8.3.0...v8.3.1) (2026-05-06)

### Miscellaneous Chores

* **deps-dev:** bump sinon from 21.1.2 to 22.0.0 ([#1158](https://github.com/appium/appium-espresso-driver/issues/1158)) ([c8ee136](https://github.com/appium/appium-espresso-driver/commit/c8ee1362b4b60ab8a8711ecfec2c5d639ad1e8f8))
* **deps:** bump androidGradlePlugin in /espresso-server ([#1159](https://github.com/appium/appium-espresso-driver/issues/1159)) ([b31ce92](https://github.com/appium/appium-espresso-driver/commit/b31ce92461cfeafb76cf159c41a0e1da49858419))

## [8.3.0](https://github.com/appium/appium-espresso-driver/compare/v8.2.2...v8.3.0) (2026-05-04)

### Features

* Ditch bluebird ([#1157](https://github.com/appium/appium-espresso-driver/issues/1157)) ([2dddde9](https://github.com/appium/appium-espresso-driver/commit/2dddde93099756f4c74a6f533f73a793777a93d3))

## [8.2.2](https://github.com/appium/appium-espresso-driver/compare/v8.2.1...v8.2.2) (2026-05-04)

### Miscellaneous Chores

* **deps:** bump gradle-wrapper from 9.4.1 to 9.5.0 in /espresso-server ([#1156](https://github.com/appium/appium-espresso-driver/issues/1156)) ([c221ecf](https://github.com/appium/appium-espresso-driver/commit/c221ecfcdef70c942e44a5995d74a2576d32176d))

## [8.2.1](https://github.com/appium/appium-espresso-driver/compare/v8.2.0...v8.2.1) (2026-04-23)

### Miscellaneous Chores

* **deps:** bump androidGradlePlugin in /espresso-server ([#1155](https://github.com/appium/appium-espresso-driver/issues/1155)) ([f1a8c4b](https://github.com/appium/appium-espresso-driver/commit/f1a8c4b0dfc8c41767631ab1ced1d8499e0f09ae))

## [8.2.0](https://github.com/appium/appium-espresso-driver/compare/v8.1.0...v8.2.0) (2026-04-20)

### Features

* Add a possibility to build espresso without compose support ([#1153](https://github.com/appium/appium-espresso-driver/issues/1153)) ([1753aaa](https://github.com/appium/appium-espresso-driver/commit/1753aaa2c425bea12eca13342d8b2a0e695ae761))

### Bug Fixes

* allow Java 17+ ([#1154](https://github.com/appium/appium-espresso-driver/issues/1154)) ([741954d](https://github.com/appium/appium-espresso-driver/commit/741954dfc830b2040417a06fda51d7b9f4cfcf84))

## [8.1.0](https://github.com/appium/appium-espresso-driver/compare/v8.0.0...v8.1.0) (2026-04-18)

### Features

* add version catalog for Dependabot ([#1152](https://github.com/appium/appium-espresso-driver/issues/1152)) ([16ce10e](https://github.com/appium/appium-espresso-driver/commit/16ce10ea5e32ece75d5e7e55307d2fe2ccc20bc7))

## [8.0.0](https://github.com/appium/appium-espresso-driver/compare/v7.2.1...v8.0.0) (2026-04-18)

### ⚠ BREAKING CHANGES

* The default kotlin version is set to 2.3.20
* The required build tools version is set to 36.0.0
* Dropped AGP 8.x

### Features

* Bump Gradle version ([#1151](https://github.com/appium/appium-espresso-driver/issues/1151)) ([1ae46bd](https://github.com/appium/appium-espresso-driver/commit/1ae46bd5025674e74bbf298c2d70a70b91e4eb60))

## [7.2.1](https://github.com/appium/appium-espresso-driver/compare/v7.2.0...v7.2.1) (2026-04-17)

### Miscellaneous Chores

* **deps-dev:** bump typescript from 5.9.3 to 6.0.3 ([#1150](https://github.com/appium/appium-espresso-driver/issues/1150)) ([3ca21c5](https://github.com/appium/appium-espresso-driver/commit/3ca21c5471830b7c7e8bb0d6cb7c9b00ca4f468a))

## [7.2.0](https://github.com/appium/appium-espresso-driver/compare/v7.1.2...v7.2.0) (2026-04-08)

### Features

* Migrate scripts to mjs/ESM format ([#1149](https://github.com/appium/appium-espresso-driver/issues/1149)) ([cffd424](https://github.com/appium/appium-espresso-driver/commit/cffd424917938f83beaea2752ccd9fd73ab67d3f))

## [7.1.2](https://github.com/appium/appium-espresso-driver/compare/v7.1.1...v7.1.2) (2026-04-08)

### Miscellaneous Chores

* Make wdio dependency more flexible ([e53646d](https://github.com/appium/appium-espresso-driver/commit/e53646d83a62e135fcca4a2287986ab94d55f5f8))

## [7.1.1](https://github.com/appium/appium-espresso-driver/compare/v7.1.0...v7.1.1) (2026-03-25)

### Miscellaneous Chores

* **deps:** bump gradle/actions from 5 to 6 ([#1146](https://github.com/appium/appium-espresso-driver/issues/1146)) ([0a74757](https://github.com/appium/appium-espresso-driver/commit/0a74757ea935d9621538465cdbcb25db95546950))

## [7.1.0](https://github.com/appium/appium-espresso-driver/compare/v7.0.0...v7.1.0) (2026-03-24)

### Features

* add mobile: setStylusHandwriting behind a security flag ([#1142](https://github.com/appium/appium-espresso-driver/issues/1142)) ([d063d0e](https://github.com/appium/appium-espresso-driver/commit/d063d0e3acd8f694e26cc08ae237506ed385f401))

## [7.0.0](https://github.com/appium/appium-espresso-driver/compare/v6.4.0...v7.0.0) (2026-02-21)

### ⚠ BREAKING CHANGES

* modify the mobile:listApps style to follow XCUITest driver format

### Bug Fixes

* modify the format of listApps to follow xcuitest format ([#1139](https://github.com/appium/appium-espresso-driver/issues/1139)) ([3f1f5fb](https://github.com/appium/appium-espresso-driver/commit/3f1f5fbd069a856646ca684d3830dc7e0df228a3))

## [6.4.0](https://github.com/appium/appium-espresso-driver/compare/v6.3.10...v6.4.0) (2026-02-18)

### Features

* add mobile:listApps ([#1137](https://github.com/appium/appium-espresso-driver/issues/1137)) ([612c656](https://github.com/appium/appium-espresso-driver/commit/612c656946f7252f2007b83f4ef7ab00da9b5fa5))

## [6.3.10](https://github.com/appium/appium-espresso-driver/compare/v6.3.9...v6.3.10) (2026-02-16)

### Bug Fixes

* format ([#1136](https://github.com/appium/appium-espresso-driver/issues/1136)) ([c293ad0](https://github.com/appium/appium-espresso-driver/commit/c293ad0a9b10a819d02f1576746046436e53c50e))

## [6.3.9](https://github.com/appium/appium-espresso-driver/compare/v6.3.8...v6.3.9) (2026-01-31)

### Miscellaneous Chores

* **deps:** bump asyncbox from 4.1.1 to 6.1.0 ([#1134](https://github.com/appium/appium-espresso-driver/issues/1134)) ([70408e5](https://github.com/appium/appium-espresso-driver/commit/70408e56417332a3a3a87ec6bd184b03117dae8b))

## [6.3.8](https://github.com/appium/appium-espresso-driver/compare/v6.3.7...v6.3.8) (2026-01-28)

### Miscellaneous Chores

* **deps-dev:** bump @appium/eslint-config-appium-ts from 2.0.5 to 3.0.0 ([#1133](https://github.com/appium/appium-espresso-driver/issues/1133)) ([36b0e00](https://github.com/appium/appium-espresso-driver/commit/36b0e0076fce454e75b93f43699caf6f11e628c8))

## [6.3.7](https://github.com/appium/appium-espresso-driver/compare/v6.3.6...v6.3.7) (2026-01-27)

### Miscellaneous Chores

* use gradle 8.14 ([#1132](https://github.com/appium/appium-espresso-driver/issues/1132)) ([41b2c11](https://github.com/appium/appium-espresso-driver/commit/41b2c11677dd779234688ceaaf737e35ec5b48e9))

## [6.3.6](https://github.com/appium/appium-espresso-driver/compare/v6.3.5...v6.3.6) (2026-01-23)

### Miscellaneous Chores

* Migrate index to typescript ([#1128](https://github.com/appium/appium-espresso-driver/issues/1128)) ([e99c476](https://github.com/appium/appium-espresso-driver/commit/e99c47641318e75d9d07988b1cb688c287ebdf01))

## [6.3.5](https://github.com/appium/appium-espresso-driver/compare/v6.3.4...v6.3.5) (2026-01-17)

### Miscellaneous Chores

* Migrate the rest of commands to typescript ([#1125](https://github.com/appium/appium-espresso-driver/issues/1125)) ([83edd51](https://github.com/appium/appium-espresso-driver/commit/83edd51b1639a560a735b17518aa29c217e826bc))

## [6.3.4](https://github.com/appium/appium-espresso-driver/compare/v6.3.3...v6.3.4) (2026-01-17)

### Miscellaneous Chores

* Migrate various commands to typescript (part 1) ([#1124](https://github.com/appium/appium-espresso-driver/issues/1124)) ([ed66c3b](https://github.com/appium/appium-espresso-driver/commit/ed66c3bcec7bf19dd6eceb69080ccbfd56771705))

## [6.3.3](https://github.com/appium/appium-espresso-driver/compare/v6.3.2...v6.3.3) (2026-01-16)

### Miscellaneous Chores

* **deps-dev:** bump @types/chai-as-promised from 7.1.8 to 8.0.2 ([#1118](https://github.com/appium/appium-espresso-driver/issues/1118)) ([bd2971f](https://github.com/appium/appium-espresso-driver/commit/bd2971f45cf50ec5fd7f85e21fb4fa30db8e0bd0))

## [6.3.2](https://github.com/appium/appium-espresso-driver/compare/v6.3.1...v6.3.2) (2025-12-23)

### Miscellaneous Chores

* **deps:** bump teen_process from 3.0.6 to 4.0.6 ([#1123](https://github.com/appium/appium-espresso-driver/issues/1123)) ([242df8a](https://github.com/appium/appium-espresso-driver/commit/242df8ab1e4611d95aa0e2f0882b8970d78b150c))

## [6.3.1](https://github.com/appium/appium-espresso-driver/compare/v6.3.0...v6.3.1) (2025-12-18)

### Miscellaneous Chores

* **deps:** bump asyncbox from 3.0.0 to 4.0.1 ([#1122](https://github.com/appium/appium-espresso-driver/issues/1122)) ([af0a7a3](https://github.com/appium/appium-espresso-driver/commit/af0a7a389c92ae645b291537b9741a623a58a396))

## [6.3.0](https://github.com/appium/appium-espresso-driver/compare/v6.2.4...v6.3.0) (2025-12-13)

### Features

* Migrate parts of the codebase to typescript ([#1121](https://github.com/appium/appium-espresso-driver/issues/1121)) ([7a1cf15](https://github.com/appium/appium-espresso-driver/commit/7a1cf152cf8113a5687e463126850662c44348ac))

## [6.2.4](https://github.com/appium/appium-espresso-driver/compare/v6.2.3...v6.2.4) (2025-12-13)

### Miscellaneous Chores

* **deps:** remove source-map-support ([#1117](https://github.com/appium/appium-espresso-driver/issues/1117)) ([7bde87a](https://github.com/appium/appium-espresso-driver/commit/7bde87aa5d1f9cc388b1bb675cd4c4c2ed911354))

## [6.2.3](https://github.com/appium/appium-espresso-driver/compare/v6.2.2...v6.2.3) (2025-12-13)

### Miscellaneous Chores

* **deps:** bump actions/cache from 4 to 5 ([#1120](https://github.com/appium/appium-espresso-driver/issues/1120)) ([4ca970f](https://github.com/appium/appium-espresso-driver/commit/4ca970f87851e31a869afd56c052cc58b341e81a))

## [6.2.2](https://github.com/appium/appium-espresso-driver/compare/v6.2.1...v6.2.2) (2025-12-12)

### Miscellaneous Chores

* **deps-dev:** bump @types/chai from 4.3.20 to 5.2.3 ([#1119](https://github.com/appium/appium-espresso-driver/issues/1119)) ([9716974](https://github.com/appium/appium-espresso-driver/commit/971697447164da71f24a56f9b544e0acafd03699))

## [6.2.1](https://github.com/appium/appium-espresso-driver/compare/v6.2.0...v6.2.1) (2025-12-11)

### Miscellaneous Chores

* **deps-dev:** bump @types/node from 24.10.3 to 25.0.0 ([#1115](https://github.com/appium/appium-espresso-driver/issues/1115)) ([fb4f355](https://github.com/appium/appium-espresso-driver/commit/fb4f35519fb516b29a92780117c28f95818bc2e9))

## [6.2.0](https://github.com/appium/appium-espresso-driver/compare/v6.1.0...v6.2.0) (2025-12-09)

### Features

* add appium:adbListenAllNetwork with espresso:adb_listen_all_network flag to add -a option for adb ([#1114](https://github.com/appium/appium-espresso-driver/issues/1114)) ([ba48baa](https://github.com/appium/appium-espresso-driver/commit/ba48baac72a78cfbafe410f27b651e76431b3d53))

## [6.1.0](https://github.com/appium/appium-espresso-driver/compare/v6.0.8...v6.1.0) (2025-11-21)

### Features

* add context for BiDi - log.entryAdded event ([#1110](https://github.com/appium/appium-espresso-driver/issues/1110)) ([074654b](https://github.com/appium/appium-espresso-driver/commit/074654ba142e2a10095117fd7b42fe28d5789046))

## [6.0.8](https://github.com/appium/appium-espresso-driver/compare/v6.0.7...v6.0.8) (2025-11-21)

### Miscellaneous Chores

* **deps:** bump actions/checkout from 5 to 6 ([#1109](https://github.com/appium/appium-espresso-driver/issues/1109)) ([82bf71a](https://github.com/appium/appium-espresso-driver/commit/82bf71a2a308a25982d9c8ee44df67c03129cf82))

## [6.0.7](https://github.com/appium/appium-espresso-driver/compare/v6.0.6...v6.0.7) (2025-11-19)

### Miscellaneous Chores

* **deps-dev:** bump @types/sinon from 17.0.4 to 21.0.0 ([#1107](https://github.com/appium/appium-espresso-driver/issues/1107)) ([f687919](https://github.com/appium/appium-espresso-driver/commit/f687919a407ae691d2504b7c6fce56367d764005))

## [6.0.6](https://github.com/appium/appium-espresso-driver/compare/v6.0.5...v6.0.6) (2025-11-15)

### Miscellaneous Chores

* publish via trusted publisher ([#1106](https://github.com/appium/appium-espresso-driver/issues/1106)) ([755cc5b](https://github.com/appium/appium-espresso-driver/commit/755cc5b51cfcdb25fe6ef1b4a25c87eb42a6c963))

## [6.0.5](https://github.com/appium/appium-espresso-driver/compare/v6.0.4...v6.0.5) (2025-10-31)

### Miscellaneous Chores

* **deps:** bump actions/checkout from 4 to 5 ([#1101](https://github.com/appium/appium-espresso-driver/issues/1101)) ([328773b](https://github.com/appium/appium-espresso-driver/commit/328773b38b1a1156cad1b4f222aa90be31412c4b))

## [6.0.4](https://github.com/appium/appium-espresso-driver/compare/v6.0.3...v6.0.4) (2025-10-31)

### Miscellaneous Chores

* **deps:** bump actions/cache from 3 to 4 ([#1100](https://github.com/appium/appium-espresso-driver/issues/1100)) ([b801f1b](https://github.com/appium/appium-espresso-driver/commit/b801f1ba8d4f6aece052fc396f1ceb45fdf74f98))
* **deps:** bump actions/setup-java from 4 to 5 ([#1102](https://github.com/appium/appium-espresso-driver/issues/1102)) ([41f8baf](https://github.com/appium/appium-espresso-driver/commit/41f8baf9688d7bfeaadc8f3516f6458102c31083))
* **deps:** bump actions/setup-node from 4 to 6 ([#1103](https://github.com/appium/appium-espresso-driver/issues/1103)) ([9fb79e4](https://github.com/appium/appium-espresso-driver/commit/9fb79e400bcc7e82b0d89f716f8f3e96f24f5846))
* **deps:** bump gradle/actions from 4 to 5 ([#1104](https://github.com/appium/appium-espresso-driver/issues/1104)) ([55baef9](https://github.com/appium/appium-espresso-driver/commit/55baef929fc8ae315d91e7005f0045137641f282))

## [6.0.3](https://github.com/appium/appium-espresso-driver/compare/v6.0.2...v6.0.3) (2025-10-31)

### Miscellaneous Chores

* Bump gradle to 8.13 ([#1098](https://github.com/appium/appium-espresso-driver/issues/1098)) ([a4cbbfb](https://github.com/appium/appium-espresso-driver/commit/a4cbbfb754c4de1443b865f21c900e2c1c799391))

## [6.0.2](https://github.com/appium/appium-espresso-driver/compare/v6.0.1...v6.0.2) (2025-10-28)

### Miscellaneous Chores

* bump io.appium.settings to 7.0.1 basis ([#1097](https://github.com/appium/appium-espresso-driver/issues/1097)) ([231712c](https://github.com/appium/appium-espresso-driver/commit/231712c608498358c86758e1a7a329b83b74983c))

## [6.0.1](https://github.com/appium/appium-espresso-driver/compare/v6.0.0...v6.0.1) (2025-10-28)

### Miscellaneous Chores

* **deps:** bump io.appium.settings from 6.0.8 to 7.0.0 and appium-android-driver to 12 ([#1096](https://github.com/appium/appium-espresso-driver/issues/1096)) ([29d336c](https://github.com/appium/appium-espresso-driver/commit/29d336c5bf8788354985609016d86f49d194429e))

## [6.0.0](https://github.com/appium/appium-espresso-driver/compare/v5.0.4...v6.0.0) (2025-10-25)

### ⚠ BREAKING CHANGES

* Dropped support of older Android API levels below 26 (Oreo)

### Features

* Set the minimum supported Android API version to 8/level 26  ([#1094](https://github.com/appium/appium-espresso-driver/issues/1094)) ([76695d5](https://github.com/appium/appium-espresso-driver/commit/76695d5b902d7434225ea3ef664e265a6fb8b7aa))

## [5.0.4](https://github.com/appium/appium-espresso-driver/compare/v5.0.3...v5.0.4) (2025-10-17)

### Miscellaneous Chores

* **deps-dev:** bump semantic-release from 24.2.9 to 25.0.0 ([#1093](https://github.com/appium/appium-espresso-driver/issues/1093)) ([b993d7a](https://github.com/appium/appium-espresso-driver/commit/b993d7ac126a6302e8519cbc4a1e995055a1085b))

### Code Refactoring

* remove unused import ([#1090](https://github.com/appium/appium-espresso-driver/issues/1090)) ([05163b3](https://github.com/appium/appium-espresso-driver/commit/05163b396c36162899bba51f3ca560f6a84ffc64))
* use optional chain for better readability ([#1092](https://github.com/appium/appium-espresso-driver/issues/1092)) ([c4c10ce](https://github.com/appium/appium-espresso-driver/commit/c4c10ce02d8da91d4d0f5c942ec0c853bdca11ee))

## [5.0.3](https://github.com/appium/appium-espresso-driver/compare/v5.0.2...v5.0.3) (2025-09-15)

### Bug Fixes

* typecheck ([#1091](https://github.com/appium/appium-espresso-driver/issues/1091)) ([70a82fd](https://github.com/appium/appium-espresso-driver/commit/70a82fda6ddbbf470079d65f5f89c31b7037b630))

### Miscellaneous Chores

* fix typos ([#1089](https://github.com/appium/appium-espresso-driver/issues/1089)) ([1c07fa8](https://github.com/appium/appium-espresso-driver/commit/1c07fa8d863029bb0db6e73b618aefcb96eebb23))

## [5.0.2](https://github.com/appium/appium-espresso-driver/compare/v5.0.1...v5.0.2) (2025-09-03)

### Bug Fixes

* fix regression of scroll gesture in mobile ([#1086](https://github.com/appium/appium-espresso-driver/issues/1086)) ([d377c7e](https://github.com/appium/appium-espresso-driver/commit/d377c7e7e7c0041fa3cac31cdd840efd0ba3fdfe))

## [5.0.1](https://github.com/appium/appium-espresso-driver/compare/v5.0.0...v5.0.1) (2025-08-23)

### Miscellaneous Chores

* **deps-dev:** bump chai from 5.3.2 to 6.0.0 ([#1082](https://github.com/appium/appium-espresso-driver/issues/1082)) ([ee645d2](https://github.com/appium/appium-espresso-driver/commit/ee645d2be1dac36080d13b1d4da7c49af6115b65))

## [5.0.0](https://github.com/appium/appium-espresso-driver/compare/v4.1.17...v5.0.0) (2025-08-19)

### ⚠ BREAKING CHANGES

* Required Node.js version has been bumped to ^20.19.0 || ^22.12.0 || >=24.0.0
* Required npm version has been bumped to >=10
* Required Appium server version has been bumped to >=3.0.0-rc.2

### Features

* Update server compatibility for appium 3 ([#1080](https://github.com/appium/appium-espresso-driver/issues/1080)) ([86b0b68](https://github.com/appium/appium-espresso-driver/commit/86b0b682d8d8abe6f643ab437d384fb4231dee31))

## [4.1.17](https://github.com/appium/appium-espresso-driver/compare/v4.1.16...v4.1.17) (2025-08-17)

### Miscellaneous Chores

* drop rimraf deps from dev deps as no references ([#1078](https://github.com/appium/appium-espresso-driver/issues/1078)) ([0c4d11d](https://github.com/appium/appium-espresso-driver/commit/0c4d11d45a99de68491c2054acda3419a5021ec0))

## [4.1.16](https://github.com/appium/appium-espresso-driver/compare/v4.1.15...v4.1.16) (2025-08-08)

### Miscellaneous Chores

* bump appium-android-driver to 10.3.11 ([#1077](https://github.com/appium/appium-espresso-driver/issues/1077)) ([2e5329c](https://github.com/appium/appium-espresso-driver/commit/2e5329cea38adc0f0fc70bb294474be7fa807a45))

## [4.1.15](https://github.com/appium/appium-espresso-driver/compare/v4.1.14...v4.1.15) (2025-07-21)

### Bug Fixes

* do not proxy commands for retrieving session data ([#1076](https://github.com/appium/appium-espresso-driver/issues/1076)) ([f2f27cc](https://github.com/appium/appium-espresso-driver/commit/f2f27cc9e25c5cd777948b6f81571466035c6a1f))

## [4.1.14](https://github.com/appium/appium-espresso-driver/compare/v4.1.13...v4.1.14) (2025-07-15)

### Bug Fixes

* handle webviewEl in mobile: webAtoms properly ([#1075](https://github.com/appium/appium-espresso-driver/issues/1075)) ([3bbd526](https://github.com/appium/appium-espresso-driver/commit/3bbd5266a16046546186f6197bcfb03ea2548fba))

## [4.1.13](https://github.com/appium/appium-espresso-driver/compare/v4.1.12...v4.1.13) (2025-06-13)

### Miscellaneous Chores

* **deps-dev:** bump sinon from 20.0.0 to 21.0.0 ([#1071](https://github.com/appium/appium-espresso-driver/issues/1071)) ([787c381](https://github.com/appium/appium-espresso-driver/commit/787c38139c58433500cba418d23befa5c1a64ac4))

## [4.1.12](https://github.com/appium/appium-espresso-driver/compare/v4.1.11...v4.1.12) (2025-06-10)

### Miscellaneous Chores

* **deps-dev:** bump @types/node from 22.15.31 to 24.0.0 ([#1070](https://github.com/appium/appium-espresso-driver/issues/1070)) ([fb88b77](https://github.com/appium/appium-espresso-driver/commit/fb88b778adf9efbc1d00ee293502c71c36507c63))

### Code Refactoring

* remove unused import in espresso-server ([#1069](https://github.com/appium/appium-espresso-driver/issues/1069)) ([4415a95](https://github.com/appium/appium-espresso-driver/commit/4415a95e82cfad38383365f96b6b66b58bb49457))
* use an object spread instead of Object.assign ([#1068](https://github.com/appium/appium-espresso-driver/issues/1068)) ([94c0a2e](https://github.com/appium/appium-espresso-driver/commit/94c0a2e246915f7c130ef2939563d3f639d8957c))

## [4.1.11](https://github.com/appium/appium-espresso-driver/compare/v4.1.10...v4.1.11) (2025-05-31)

### Miscellaneous Chores

* use for...of for better readability in test ([#1067](https://github.com/appium/appium-espresso-driver/issues/1067)) ([0b06f90](https://github.com/appium/appium-espresso-driver/commit/0b06f90f286f827507b85394f44b19a0b851a4ce))

## [4.1.10](https://github.com/appium/appium-espresso-driver/compare/v4.1.9...v4.1.10) (2025-05-30)

### Miscellaneous Chores

* fix typos ([#1066](https://github.com/appium/appium-espresso-driver/issues/1066)) ([a771933](https://github.com/appium/appium-espresso-driver/commit/a771933148a086d01a16eb7ba07d0d1112829e04))

## [4.1.9](https://github.com/appium/appium-espresso-driver/compare/v4.1.8...v4.1.9) (2025-05-30)

### Bug Fixes

* elementId is required in `mobile: clickAction` ([#1065](https://github.com/appium/appium-espresso-driver/issues/1065)) ([640065e](https://github.com/appium/appium-espresso-driver/commit/640065ef6a7078394bd3b1327b7917f45aac76b7))

## [4.1.8](https://github.com/appium/appium-espresso-driver/compare/v4.1.7...v4.1.8) (2025-05-30)

### Miscellaneous Chores

* remove unused import ([#1064](https://github.com/appium/appium-espresso-driver/issues/1064)) ([3bfc1be](https://github.com/appium/appium-espresso-driver/commit/3bfc1bec01d11e66f3c671443cd3185794643c3e))

## [4.1.7](https://github.com/appium/appium-espresso-driver/compare/v4.1.6...v4.1.7) (2025-05-30)

### Bug Fixes

* mobileClickAction ([#1063](https://github.com/appium/appium-espresso-driver/issues/1063)) ([4adff76](https://github.com/appium/appium-espresso-driver/commit/4adff76367be421cd999d887dd317e96a649d0b3))

## [4.1.6](https://github.com/appium/appium-espresso-driver/compare/v4.1.5...v4.1.6) (2025-05-21)

### Miscellaneous Chores

* **deps-dev:** bump conventional-changelog-conventionalcommits ([#1062](https://github.com/appium/appium-espresso-driver/issues/1062)) ([7efaeb2](https://github.com/appium/appium-espresso-driver/commit/7efaeb23895446b0fb17210b9fa2626efbbdbff4))

## [4.1.5](https://github.com/appium/appium-espresso-driver/compare/v4.1.4...v4.1.5) (2025-04-25)

### Miscellaneous Chores

* add deprecated: true for get clipboard ([#1060](https://github.com/appium/appium-espresso-driver/issues/1060)) ([6fdc4b5](https://github.com/appium/appium-espresso-driver/commit/6fdc4b5e6d96beacb3a16c51a2d1739bbfb760cf))

## [4.1.4](https://github.com/appium/appium-espresso-driver/compare/v4.1.3...v4.1.4) (2025-03-25)

### Miscellaneous Chores

* **deps-dev:** bump sinon from 19.0.5 to 20.0.0 ([#1057](https://github.com/appium/appium-espresso-driver/issues/1057)) ([332b46f](https://github.com/appium/appium-espresso-driver/commit/332b46fcd2d01fe971e7ab9f30cd57b5356bafbe))

## [4.1.3](https://github.com/appium/appium-espresso-driver/compare/v4.1.2...v4.1.3) (2025-03-17)

### Bug Fixes

* fix typo in mobile clipboard commands ([#1056](https://github.com/appium/appium-espresso-driver/issues/1056)) ([7f8a88e](https://github.com/appium/appium-espresso-driver/commit/7f8a88e54b5c36c3be795fd8b7e8bc054d8738a0))

## [4.1.2](https://github.com/appium/appium-espresso-driver/compare/v4.1.1...v4.1.2) (2025-03-14)

### Bug Fixes

* the return value of getConnectivity to follow the description ([4283998](https://github.com/appium/appium-espresso-driver/commit/42839985a12d3e22241d98a444987eb358addc4a))

## [4.1.1](https://github.com/appium/appium-espresso-driver/compare/v4.1.0...v4.1.1) (2025-03-10)

### Miscellaneous Chores

* bump io.appium.settings ([#1054](https://github.com/appium/appium-espresso-driver/issues/1054)) ([769d392](https://github.com/appium/appium-espresso-driver/commit/769d39201eedd5297c189b1cf1d641ed06cf050e))

## [4.1.0](https://github.com/appium/appium-espresso-driver/compare/v4.0.5...v4.1.0) (2025-02-27)

### Features

* add more params in mobile: setGeolocation ([#1052](https://github.com/appium/appium-espresso-driver/issues/1052)) ([7c9a1a1](https://github.com/appium/appium-espresso-driver/commit/7c9a1a17bc5c63ff1c30b9e5f08d2d30b7d7a374))

## [4.0.5](https://github.com/appium/appium-espresso-driver/compare/v4.0.4...v4.0.5) (2025-02-21)

### Bug Fixes

* Accept reqBasePath proxy option ([#1051](https://github.com/appium/appium-espresso-driver/issues/1051)) ([3f7bf30](https://github.com/appium/appium-espresso-driver/commit/3f7bf3088c73308e37cff081775447b4cc0dc698))

## [4.0.4](https://github.com/appium/appium-espresso-driver/compare/v4.0.3...v4.0.4) (2025-02-14)

### Miscellaneous Chores

* **deps-dev:** bump @types/node from 20.17.19 to 22.13.4 ([#1048](https://github.com/appium/appium-espresso-driver/issues/1048)) ([3f5fd5e](https://github.com/appium/appium-espresso-driver/commit/3f5fd5ee0953d9c13b5270285bffca8a43865a95))
* **deps-dev:** bump appium-chromedriver from 5.6.78 to 7.0.3 ([#1046](https://github.com/appium/appium-espresso-driver/issues/1046)) ([8c378ab](https://github.com/appium/appium-espresso-driver/commit/8c378ab605222b55d96c240efb147933d606b979))
* **deps-dev:** bump mocha from 10.8.2 to 11.1.0 ([#1049](https://github.com/appium/appium-espresso-driver/issues/1049)) ([fd55f15](https://github.com/appium/appium-espresso-driver/commit/fd55f157026616399660fc654a2e670a82bd7bae))
* **deps-dev:** bump sinon from 17.0.2 to 19.0.2 ([#1050](https://github.com/appium/appium-espresso-driver/issues/1050)) ([c7d29a1](https://github.com/appium/appium-espresso-driver/commit/c7d29a1c53263bdee6bed5a7b104a292587d8aab))

## [4.0.3](https://github.com/appium/appium-espresso-driver/compare/v4.0.2...v4.0.3) (2025-02-14)

### Miscellaneous Chores

* **deps-dev:** bump webdriverio from 8.42.0 to 9.9.0 ([#1047](https://github.com/appium/appium-espresso-driver/issues/1047)) ([54e5039](https://github.com/appium/appium-espresso-driver/commit/54e5039090a51f76a22fd2cb7761d20a4c51aa98))
* **deps-dev:** remove unused @types/sinon-chai ([#1044](https://github.com/appium/appium-espresso-driver/issues/1044)) ([c9124e1](https://github.com/appium/appium-espresso-driver/commit/c9124e1704fd55b1aa99e1b97527307ce1e36889))

## [4.0.2](https://github.com/appium/appium-espresso-driver/compare/v4.0.1...v4.0.2) (2025-02-14)

### Miscellaneous Chores

* Describe how to precompile the server into the AUT ([#1043](https://github.com/appium/appium-espresso-driver/issues/1043)) ([1a92717](https://github.com/appium/appium-espresso-driver/commit/1a92717510c5016bd1b795421805a47b54118a30))

## [4.0.1](https://github.com/appium/appium-espresso-driver/compare/v4.0.0...v4.0.1) (2025-02-14)

### Miscellaneous Chores

* add Versions.kt to commit in a release script ([e45d3a9](https://github.com/appium/appium-espresso-driver/commit/e45d3a9ec78018384701c35f652ec31a2b28056f))

## [4.0.0](https://github.com/appium/appium-espresso-driver/compare/v3.6.0...v4.0.0) (2025-02-01)

### ⚠ BREAKING CHANGES

* The following methods and properties were **removed**:
- mobileCommandsMapping
- mobileBackgroundApp
* The following methods signatures were **changed**:
- mobileSwipe
- mobileScrollToPage
- mobileClickAction
- mobileNavigateTo
- mobileIsToastVisible
- mobileOpenDrawer
- mobileCloseDrawer
- mobileSetDate
- mobileSetTime
- mobileBackdoor
- mobileFlashElement
- mobileUiautomator
- mobileWebAtoms
- mobileDismissAutofill
- mobileRegisterIdlingResources
- mobileUnregisterIdlingResources
- mobilePressKey
- mobileSetClipboard
- mobileStartService
- mobileStopService
- mobileStartActivity
- mobileScreenshots

Based on https://github.com/appium/appium-android-driver/pull/982

### Features

* Add support of executeMethodMap ([#1042](https://github.com/appium/appium-espresso-driver/issues/1042)) ([00a38a2](https://github.com/appium/appium-espresso-driver/commit/00a38a2c095ed7aadb8fc7a277e148b8f723616e))

## [3.6.0](https://github.com/appium/appium-espresso-driver/compare/v3.5.4...v3.6.0) (2025-01-24)

### Features

* bump appium-adb to handle screenState=SCREEN_STATE_OFF as locked ([#1041](https://github.com/appium/appium-espresso-driver/issues/1041)) ([3a988d6](https://github.com/appium/appium-espresso-driver/commit/3a988d6082320c0b9f013ad8c9c3326d598ee611))

## [3.5.4](https://github.com/appium/appium-espresso-driver/compare/v3.5.3...v3.5.4) (2025-01-16)

### Miscellaneous Chores

* bump io.appium.settings to include the broad cast receiver update ([af47f59](https://github.com/appium/appium-espresso-driver/commit/af47f598c1925a527859ba518755a21b10904dce))

## [3.5.3](https://github.com/appium/appium-espresso-driver/compare/v3.5.2...v3.5.3) (2025-01-08)

### Miscellaneous Chores

* bump eslint-config-appium-ts ([#1038](https://github.com/appium/appium-espresso-driver/issues/1038)) ([7873f54](https://github.com/appium/appium-espresso-driver/commit/7873f54924ee62ecf02f654dbfcb3b188ec0989d))

## [3.5.2](https://github.com/appium/appium-espresso-driver/compare/v3.5.1...v3.5.2) (2024-12-13)

### Miscellaneous Chores

* Replace occurrences of the deprecated errorAndThrow API ([#1035](https://github.com/appium/appium-espresso-driver/issues/1035)) ([3694dbc](https://github.com/appium/appium-espresso-driver/commit/3694dbce3c2054d7116144a3fb03169a9c6c9545))

## [3.5.1](https://github.com/appium/appium-espresso-driver/compare/v3.5.0...v3.5.1) (2024-11-11)

### Miscellaneous Chores

* bump adb to include supporting activities with unicode chars ([#1032](https://github.com/appium/appium-espresso-driver/issues/1032)) ([c59abb7](https://github.com/appium/appium-espresso-driver/commit/c59abb75e2a629c040b96c385e74b55fd4e3d401))

## [3.5.0](https://github.com/appium/appium-espresso-driver/compare/v3.4.0...v3.5.0) (2024-09-23)

### Features

* Document mobile geolocation APIs ([#1029](https://github.com/appium/appium-espresso-driver/issues/1029)) ([a288990](https://github.com/appium/appium-espresso-driver/commit/a288990f5d90720969d2be25c782e883b7a071c7))

## [3.4.0](https://github.com/appium/appium-espresso-driver/compare/v3.3.1...v3.4.0) (2024-09-17)

### Features

* Bump android driver ([#1028](https://github.com/appium/appium-espresso-driver/issues/1028)) ([0207af4](https://github.com/appium/appium-espresso-driver/commit/0207af4ce96b948b25969f612c57220ce8f5a5e1))

## [3.3.1](https://github.com/appium/appium-espresso-driver/compare/v3.3.0...v3.3.1) (2024-07-31)

### Bug Fixes

* Cache children when traversing ([#1027](https://github.com/appium/appium-espresso-driver/issues/1027)) ([eaff37d](https://github.com/appium/appium-espresso-driver/commit/eaff37dd08150016be982a96e40c9ddb1b424639))

## [3.3.0](https://github.com/appium/appium-espresso-driver/compare/v3.2.1...v3.3.0) (2024-07-16)

### Features

* Introduce server status validation ([#1024](https://github.com/appium/appium-espresso-driver/issues/1024)) ([392a5d4](https://github.com/appium/appium-espresso-driver/commit/392a5d46fb261e0e4232ef153c693f3f57d3b8ba))

## [3.2.1](https://github.com/appium/appium-espresso-driver/compare/v3.2.0...v3.2.1) (2024-07-15)

### Miscellaneous Chores

* Bump android driver ([#1023](https://github.com/appium/appium-espresso-driver/issues/1023)) ([938d77b](https://github.com/appium/appium-espresso-driver/commit/938d77b9c86ea49b69fc654c7508baac66738574))

## [3.2.0](https://github.com/appium/appium-espresso-driver/compare/v3.1.0...v3.2.0) (2024-07-15)

### Features

* Add proper info to the /status API response ([#1022](https://github.com/appium/appium-espresso-driver/issues/1022)) ([4602a6f](https://github.com/appium/appium-espresso-driver/commit/4602a6fe4a03915a96db9f33dfa7f5b0d77e121d))

## [3.1.0](https://github.com/appium/appium-espresso-driver/compare/v3.0.0...v3.1.0) (2024-07-11)

### Features

* Publish Espresso server library to JitPack ([#1021](https://github.com/appium/appium-espresso-driver/issues/1021)) ([9445667](https://github.com/appium/appium-espresso-driver/commit/94456673880e591808e06db57da1d21ec823ec0c))

## [3.0.0](https://github.com/appium/appium-espresso-driver/compare/v2.44.2...v3.0.0) (2024-07-10)

### ⚠ BREAKING CHANGES

* `appiumZipAlign` Gradle property has been removed as it didn't have any effect

### Features

* Make it possible to consume Espresso server as a library ([#1020](https://github.com/appium/appium-espresso-driver/issues/1020)) ([1bf4a92](https://github.com/appium/appium-espresso-driver/commit/1bf4a928a32501071ae88e7f16d2521b29859aa9))

## [2.44.2](https://github.com/appium/appium-espresso-driver/compare/v2.44.1...v2.44.2) (2024-07-09)

### Miscellaneous Chores

* Remove extra import ([7d8dbfd](https://github.com/appium/appium-espresso-driver/commit/7d8dbfd9b44052935fd707d26c5816d4bcca50cc))

## [2.44.1](https://github.com/appium/appium-espresso-driver/compare/v2.44.0...v2.44.1) (2024-07-04)

### Miscellaneous Chores

* Improve gradle log strings handling ([#1019](https://github.com/appium/appium-espresso-driver/issues/1019)) ([7ab3404](https://github.com/appium/appium-espresso-driver/commit/7ab3404809a4c1c4ffc4286bb318d4d3351b5365))

## [2.44.0](https://github.com/appium/appium-espresso-driver/compare/v2.43.0...v2.44.0) (2024-06-28)

### Features

* Add mobile: wrappers to clipboard APIs ([#1018](https://github.com/appium/appium-espresso-driver/issues/1018)) ([13beafb](https://github.com/appium/appium-espresso-driver/commit/13beafb705ad1056fcf3ca8f4cad89fd7af6ca3b))

## [2.43.0](https://github.com/appium/appium-espresso-driver/compare/v2.42.1...v2.43.0) (2024-06-23)

### Features

* Document injectedImageProperties capability ([#1017](https://github.com/appium/appium-espresso-driver/issues/1017)) ([fd6dc1c](https://github.com/appium/appium-espresso-driver/commit/fd6dc1c4cf9f481914701b33ad6d265888d976b7))

## [2.42.1](https://github.com/appium/appium-espresso-driver/compare/v2.42.0...v2.42.1) (2024-06-23)

### Miscellaneous Chores

* Bump chai and chai-as-promised ([#1016](https://github.com/appium/appium-espresso-driver/issues/1016)) ([f3ed4f0](https://github.com/appium/appium-espresso-driver/commit/f3ed4f0a537c352c5805ff557106e9e58b01b49d))

## [2.42.0](https://github.com/appium/appium-espresso-driver/compare/v2.41.0...v2.42.0) (2024-06-16)

### Features

* bump default gradle plugin to 8.5.0 and target sdk to 34 ([#1015](https://github.com/appium/appium-espresso-driver/issues/1015)) ([e3f6612](https://github.com/appium/appium-espresso-driver/commit/e3f6612e99d5a207dc31c76448397eda8621ab42))

## [2.41.0](https://github.com/appium/appium-espresso-driver/compare/v2.40.6...v2.41.0) (2024-06-16)

### Features

* bump default gradle wrapper to 8.7.0 and android plugin to 8.0.0 ([#1014](https://github.com/appium/appium-espresso-driver/issues/1014)) ([2faa66e](https://github.com/appium/appium-espresso-driver/commit/2faa66ea2a89b2f96b0dd7748e6a95bae4531aab))

## [2.40.6](https://github.com/appium/appium-espresso-driver/compare/v2.40.5...v2.40.6) (2024-06-14)

### Bug Fixes

* Add a workaround for wrong adb exit code on service stop ([#1012](https://github.com/appium/appium-espresso-driver/issues/1012)) ([98499bc](https://github.com/appium/appium-espresso-driver/commit/98499bcb148ca2f6298f421d6cd4f9a4c04ab30f))

## [2.40.5](https://github.com/appium/appium-espresso-driver/compare/v2.40.4...v2.40.5) (2024-06-13)

### Bug Fixes

* type error in the build ([#1011](https://github.com/appium/appium-espresso-driver/issues/1011)) ([38d7854](https://github.com/appium/appium-espresso-driver/commit/38d7854ab21128a9d5b6792846413d420c75534e))

## [2.40.4](https://github.com/appium/appium-espresso-driver/compare/v2.40.3...v2.40.4) (2024-06-10)

### Miscellaneous Chores

* use latest io.appium.settings ([#1010](https://github.com/appium/appium-espresso-driver/issues/1010)) ([ff816cf](https://github.com/appium/appium-espresso-driver/commit/ff816cf26645a1b8bc74001bc99d7577fc8c6fe3))

## [2.40.3](https://github.com/appium/appium-espresso-driver/compare/v2.40.2...v2.40.3) (2024-06-04)

### Miscellaneous Chores

* bump semantic-release from 23.1.1 to 24.0.0 and conventional-changelog-conventionalcommits to 8.0.0 ([#1008](https://github.com/appium/appium-espresso-driver/issues/1008)) ([83ecab6](https://github.com/appium/appium-espresso-driver/commit/83ecab6cc56eca3da2ac05e07196ba0843a1bc01))

## [2.40.2](https://github.com/appium/appium-espresso-driver/compare/v2.40.1...v2.40.2) (2024-05-28)


### Miscellaneous Chores

* set animation scale via settings for api level 26+ ([#1007](https://github.com/appium/appium-espresso-driver/issues/1007)) ([5dec6be](https://github.com/appium/appium-espresso-driver/commit/5dec6be6b8f8114d3b3cbda1d58e34633d12d232))

## [2.40.1](https://github.com/appium/appium-espresso-driver/compare/v2.40.0...v2.40.1) (2024-05-16)


### Miscellaneous Chores

* Update dev dependencies ([72e6175](https://github.com/appium/appium-espresso-driver/commit/72e6175b01196261b5fd39482f0b6637e8099188))

## [2.40.0](https://github.com/appium/appium-espresso-driver/compare/v2.39.0...v2.40.0) (2024-05-12)


### Features

* Align execute methods implementation with other android drivers ([#1005](https://github.com/appium/appium-espresso-driver/issues/1005)) ([dcd49f3](https://github.com/appium/appium-espresso-driver/commit/dcd49f3c171932fc75126e2b2d72292d621e5664))

## [2.39.0](https://github.com/appium/appium-espresso-driver/compare/v2.38.3...v2.39.0) (2024-05-10)


### Features

* add user option for mobile: isAppInstalled ([#1004](https://github.com/appium/appium-espresso-driver/issues/1004)) ([590788f](https://github.com/appium/appium-espresso-driver/commit/590788fbb3dda79b4b21479a0c9c492ae79c1148))

## [2.38.3](https://github.com/appium/appium-espresso-driver/compare/v2.38.2...v2.38.3) (2024-05-04)


### Miscellaneous Chores

* fix type and CI update ([#1000](https://github.com/appium/appium-espresso-driver/issues/1000)) ([20287b7](https://github.com/appium/appium-espresso-driver/commit/20287b709046601c24cfe9637cb04531010012a3))

## [2.38.2](https://github.com/appium/appium-espresso-driver/compare/v2.38.1...v2.38.2) (2024-04-18)


### Bug Fixes

* Set `shell` option to true while running gradle script on Windows ([#997](https://github.com/appium/appium-espresso-driver/issues/997)) ([3159c21](https://github.com/appium/appium-espresso-driver/commit/3159c21fbed60719a1b63837c5f4f4205d3499d4))

## [2.38.1](https://github.com/appium/appium-espresso-driver/compare/v2.38.0...v2.38.1) (2024-04-12)


### Bug Fixes

* Fix compose driver for compose 1.6.x method signature change ([#995](https://github.com/appium/appium-espresso-driver/issues/995)) ([41f1b8d](https://github.com/appium/appium-espresso-driver/commit/41f1b8dc313f592316e37302ffc6ceb6f9b5a7d6))

## [2.38.0](https://github.com/appium/appium-espresso-driver/compare/v2.37.3...v2.38.0) (2024-04-10)


### Features

* Add the support of `timeZone` capability ([#994](https://github.com/appium/appium-espresso-driver/issues/994)) ([834fffe](https://github.com/appium/appium-espresso-driver/commit/834fffe6dac944a6955f0f5607c49c569a7363d2))

## [2.37.3](https://github.com/appium/appium-espresso-driver/compare/v2.37.2...v2.37.3) (2024-04-09)


### Miscellaneous Chores

* Remove extra imports ([7390b9f](https://github.com/appium/appium-espresso-driver/commit/7390b9fbfff6973b2aff49f5881a7ae32f3623e1))

## [2.37.2](https://github.com/appium/appium-espresso-driver/compare/v2.37.1...v2.37.2) (2024-04-09)


### Miscellaneous Chores

* **deps-dev:** bump @typescript-eslint/parser from 6.21.0 to 7.6.0 ([#993](https://github.com/appium/appium-espresso-driver/issues/993)) ([6f06325](https://github.com/appium/appium-espresso-driver/commit/6f063255cf03b55f815e0a30c08e69a830bebe37))

## [2.37.1](https://github.com/appium/appium-espresso-driver/compare/v2.37.0...v2.37.1) (2024-03-19)


### Miscellaneous Chores

* bump android driver ([#989](https://github.com/appium/appium-espresso-driver/issues/989)) ([ea064aa](https://github.com/appium/appium-espresso-driver/commit/ea064aae085957a7e8024169ec9ad74907c285ba))

## [2.37.0](https://github.com/appium/appium-espresso-driver/compare/v2.36.2...v2.37.0) (2024-03-18)


### Features

* add mobile:startLogsBroadcast and mobile:stopLogsBroadcast ([#988](https://github.com/appium/appium-espresso-driver/issues/988)) ([94db792](https://github.com/appium/appium-espresso-driver/commit/94db79260b6b764a7592ba486cc4055755af3600))

## [2.36.2](https://github.com/appium/appium-espresso-driver/compare/v2.36.1...v2.36.2) (2024-03-07)


### Miscellaneous Chores

* bump typescript ([eb5d06a](https://github.com/appium/appium-espresso-driver/commit/eb5d06acb735c115a006776e02416c0ceb00c28d))

## [2.36.1](https://github.com/appium/appium-espresso-driver/compare/v2.36.0...v2.36.1) (2024-02-12)


### Miscellaneous Chores

* **deps:** bump appium-android-driver from 8.4.0 to 9.0.0 ([#981](https://github.com/appium/appium-espresso-driver/issues/981)) ([ebc6220](https://github.com/appium/appium-espresso-driver/commit/ebc6220a1e34c171c7834941aee4725e056cc6e4))

## [2.36.0](https://github.com/appium/appium-espresso-driver/compare/v2.35.0...v2.36.0) (2024-02-09)


### Features

* add checkVersion option for mobile:installApp ([#980](https://github.com/appium/appium-espresso-driver/issues/980)) ([a0438b8](https://github.com/appium/appium-espresso-driver/commit/a0438b8993524f0e216a2c661cae6dd66c21611c))

## [2.35.0](https://github.com/appium/appium-espresso-driver/compare/v2.34.4...v2.35.0) (2024-02-08)


### Features

* Improve the documentation on unlock ([#979](https://github.com/appium/appium-espresso-driver/issues/979)) ([15ae78b](https://github.com/appium/appium-espresso-driver/commit/15ae78b3dbe6e35b26d1374b3e1935b457d5014d))

## [2.34.4](https://github.com/appium/appium-espresso-driver/compare/v2.34.3...v2.34.4) (2024-02-06)


### Bug Fixes

* proxy request to the espresso server with nativeWebScreenshot ([#978](https://github.com/appium/appium-espresso-driver/issues/978)) ([172ce35](https://github.com/appium/appium-espresso-driver/commit/172ce3554e62f7927eac8fd62756299eb3057967))

## [2.34.3](https://github.com/appium/appium-espresso-driver/compare/v2.34.2...v2.34.3) (2024-02-04)


### Miscellaneous Chores

* remove precommit stuff as same as other repos ([#977](https://github.com/appium/appium-espresso-driver/issues/977)) ([01d18ab](https://github.com/appium/appium-espresso-driver/commit/01d18abb59ed1f1e1f0244c05e6cde7fe0e24b33))

## [2.34.2](https://github.com/appium/appium-espresso-driver/compare/v2.34.1...v2.34.2) (2024-02-02)


### Bug Fixes

* add overload to fix type issue ([#976](https://github.com/appium/appium-espresso-driver/issues/976)) ([935be1e](https://github.com/appium/appium-espresso-driver/commit/935be1e27c4b0f9f32a6cf5165e9bd5d5e1472d5))

## [2.34.1](https://github.com/appium/appium-espresso-driver/compare/v2.34.0...v2.34.1) (2024-01-26)


### Bug Fixes

* createADB ([#974](https://github.com/appium/appium-espresso-driver/issues/974)) ([5b5376e](https://github.com/appium/appium-espresso-driver/commit/5b5376ed0dd2e845953b189e5dbc0dc82709e7a2))

## [2.34.0](https://github.com/appium/appium-espresso-driver/compare/v2.33.2...v2.34.0) (2024-01-26)


### Features

* Bump appium-android-driver ([#973](https://github.com/appium/appium-espresso-driver/issues/973)) ([21a88cb](https://github.com/appium/appium-espresso-driver/commit/21a88cb2916beb72d023cbcfd227698982718f56))

## [2.33.2](https://github.com/appium/appium-espresso-driver/compare/v2.33.1...v2.33.2) (2024-01-16)


### Miscellaneous Chores

* **deps-dev:** bump semantic-release from 22.0.12 to 23.0.0 ([#968](https://github.com/appium/appium-espresso-driver/issues/968)) ([40d0590](https://github.com/appium/appium-espresso-driver/commit/40d0590e4029b813152997d84ee98d4cb373573d))

## [2.33.1](https://github.com/appium/appium-espresso-driver/compare/v2.33.0...v2.33.1) (2024-01-14)


### Miscellaneous Chores

* Bump appium-adb ([#967](https://github.com/appium/appium-espresso-driver/issues/967)) ([3386e9b](https://github.com/appium/appium-espresso-driver/commit/3386e9be5b2634a12f9f02b433ab6ab02bdb195e))

## [2.33.0](https://github.com/appium/appium-espresso-driver/compare/v2.32.2...v2.33.0) (2024-01-12)


### Features

* Use APIs imported from the io.appium.settings package ([#966](https://github.com/appium/appium-espresso-driver/issues/966)) ([3f8a8e3](https://github.com/appium/appium-espresso-driver/commit/3f8a8e397acc527c263c4181a06ed16af117cf9d))

## [2.32.2](https://github.com/appium/appium-espresso-driver/compare/v2.32.1...v2.32.2) (2024-01-10)


### Bug Fixes

* io.appium.settings process check as the foreground service check ([#965](https://github.com/appium/appium-espresso-driver/issues/965)) ([9d4f07f](https://github.com/appium/appium-espresso-driver/commit/9d4f07fa621fad3c6222ec43564e91c64b450b2f)), closes [appium/appium-android-driver#895](https://github.com/appium/appium-android-driver/issues/895)

## [2.32.1](https://github.com/appium/appium-espresso-driver/compare/v2.32.0...v2.32.1) (2024-01-07)


### Bug Fixes

* Import the proper support module ([#964](https://github.com/appium/appium-espresso-driver/issues/964)) ([e9afc21](https://github.com/appium/appium-espresso-driver/commit/e9afc21e1fbbedc43f43cc670c74724b9fe028a1))

## [2.32.0](https://github.com/appium/appium-espresso-driver/compare/v2.31.0...v2.32.0) (2024-01-07)


### Features

* update io.appium.settings to use newer location deps ([#963](https://github.com/appium/appium-espresso-driver/issues/963)) ([b62aa1b](https://github.com/appium/appium-espresso-driver/commit/b62aa1b46c6d87423eb328ccc2b2b7a767ae9e53))

## [2.31.0](https://github.com/appium/appium-espresso-driver/compare/v2.30.0...v2.31.0) (2024-01-06)


### Features

* Add doctor checks ([#962](https://github.com/appium/appium-espresso-driver/issues/962)) ([bb153f4](https://github.com/appium/appium-espresso-driver/commit/bb153f413b5be3cb2f1a4f79032a5f50aefd377b))

## [2.30.0](https://github.com/appium/appium-espresso-driver/compare/v2.29.3...v2.30.0) (2023-12-19)


### Features

* let mobile: getContexts gives waitForWebviewMs ([#960](https://github.com/appium/appium-espresso-driver/issues/960)) ([cefd205](https://github.com/appium/appium-espresso-driver/commit/cefd205a184187fb5c03c90defbc6acf02ed6e6d))

## [2.29.3](https://github.com/appium/appium-espresso-driver/compare/v2.29.2...v2.29.3) (2023-12-02)


### Miscellaneous Chores

* update publish.js.yml ([#957](https://github.com/appium/appium-espresso-driver/issues/957)) ([0c5936a](https://github.com/appium/appium-espresso-driver/commit/0c5936a5877a8601cf19c34b8af2c43196423220))

## [2.29.2](https://github.com/appium/appium-espresso-driver/compare/v2.29.1...v2.29.2) (2023-11-08)


### Miscellaneous Chores

* use omit to prune dev and peer ([#950](https://github.com/appium/appium-espresso-driver/issues/950)) ([bf9268a](https://github.com/appium/appium-espresso-driver/commit/bf9268a3853a8e86422d4a26d04ffca048a797c0))

## [2.29.1](https://github.com/appium/appium-espresso-driver/compare/v2.29.0...v2.29.1) (2023-11-06)


### Miscellaneous Chores

* **deps-dev:** bump @types/sinon from 10.0.20 to 17.0.0 ([#949](https://github.com/appium/appium-espresso-driver/issues/949)) ([f01b31b](https://github.com/appium/appium-espresso-driver/commit/f01b31baa621c39c9abf9b49da037e584a333fb6))

## [2.29.0](https://github.com/appium/appium-espresso-driver/compare/v2.28.2...v2.29.0) (2023-11-03)


### Features

* Add support of UiModeManager service commands ([#947](https://github.com/appium/appium-espresso-driver/issues/947)) ([320e0ac](https://github.com/appium/appium-espresso-driver/commit/320e0ac650c421ab5092af73edc49f6eae51a98d))


### Miscellaneous Chores

* Update arguments validation in several mobile extensions ([#948](https://github.com/appium/appium-espresso-driver/issues/948)) ([f90118f](https://github.com/appium/appium-espresso-driver/commit/f90118fd74b3fec544f2a1a8e1cedfe17d888dea))

## [2.28.2](https://github.com/appium/appium-espresso-driver/compare/v2.28.1...v2.28.2) (2023-11-01)


### Miscellaneous Chores

* **deps:** bump asyncbox from 2.9.4 to 3.0.0 ([#945](https://github.com/appium/appium-espresso-driver/issues/945)) ([e3173f8](https://github.com/appium/appium-espresso-driver/commit/e3173f84fe5551bf5073c37c1ef60bb152f12018))

## [2.28.1](https://github.com/appium/appium-espresso-driver/compare/v2.28.0...v2.28.1) (2023-11-01)


### Bug Fixes

* Alert text retrieval ([#944](https://github.com/appium/appium-espresso-driver/issues/944)) ([9c97ddc](https://github.com/appium/appium-espresso-driver/commit/9c97ddc647d64d19edd9d707382037eb9f0f7e5c))

## [2.28.0](https://github.com/appium/appium-espresso-driver/compare/v2.27.1...v2.28.0) (2023-10-30)


### Features

* Add 'hideKeyboard' capability ([#942](https://github.com/appium/appium-espresso-driver/issues/942)) ([367ee86](https://github.com/appium/appium-espresso-driver/commit/367ee86a233ab6a6f18bae64eec4fe2d963ed0b7))

## [2.27.1](https://github.com/appium/appium-espresso-driver/compare/v2.27.0...v2.27.1) (2023-10-30)


### Miscellaneous Chores

* **deps-dev:** bump semantic-release from 21.1.2 to 22.0.5 ([#935](https://github.com/appium/appium-espresso-driver/issues/935)) ([0d43021](https://github.com/appium/appium-espresso-driver/commit/0d43021bac8a62a3fe4a95e9ee8293ae897af686))

## [2.27.0](https://github.com/appium/appium-espresso-driver/compare/v2.26.10...v2.27.0) (2023-10-30)


### Features

* Return web atom response ([#941](https://github.com/appium/appium-espresso-driver/issues/941)) ([440a6fd](https://github.com/appium/appium-espresso-driver/commit/440a6fd98d1ec7fcc476731c1b45fce21407181b))

## [2.26.10](https://github.com/appium/appium-espresso-driver/compare/v2.26.9...v2.26.10) (2023-10-26)


### Bug Fixes

* missing /gradle.properties ([bedf0be](https://github.com/appium/appium-espresso-driver/commit/bedf0bece36efd4d4b59e6a11c8a9a483804bdce))

## [2.26.9](https://github.com/appium/appium-espresso-driver/compare/v2.26.8...v2.26.9) (2023-10-24)


### Miscellaneous Chores

* **deps-dev:** bump @typescript-eslint/eslint-plugin from 5.62.0 to 6.9.0 ([#936](https://github.com/appium/appium-espresso-driver/issues/936)) ([d93f550](https://github.com/appium/appium-espresso-driver/commit/d93f55032ad31073d51e4e701119a7c340878c06))

## [2.26.8](https://github.com/appium/appium-espresso-driver/compare/v2.26.7...v2.26.8) (2023-10-24)


### Miscellaneous Chores

* **deps-dev:** bump sinon from 16.1.3 to 17.0.0 ([#930](https://github.com/appium/appium-espresso-driver/issues/930)) ([67f64e2](https://github.com/appium/appium-espresso-driver/commit/67f64e25771cb279b3cf571f86e2bcddd3976aa6))

## [2.26.7](https://github.com/appium/appium-espresso-driver/compare/v2.26.6...v2.26.7) (2023-10-24)


### Bug Fixes

* dummy commit to trigger a release ([5daba6b](https://github.com/appium/appium-espresso-driver/commit/5daba6bd6524cae3bf7bd9cb9e2e13fae247da48))

## [2.26.6](https://github.com/appium/appium-espresso-driver/compare/v2.26.5...v2.26.6) (2023-10-24)


### Bug Fixes

* package ([#933](https://github.com/appium/appium-espresso-driver/issues/933)) ([b580870](https://github.com/appium/appium-espresso-driver/commit/b5808709a3f85c26e6a1042b02eff490f460f237))

## [2.26.5](https://github.com/appium/appium-espresso-driver/compare/v2.26.4...v2.26.5) (2023-10-24)


### Reverts

* Revert "chore(deps-dev): bump semantic-release from 20.1.3 to 22.0.5 (#916)" (#932) ([8b4fb51](https://github.com/appium/appium-espresso-driver/commit/8b4fb51caf348de463e5a0d73c35db8e4bb26f89)), closes [#916](https://github.com/appium/appium-espresso-driver/issues/916) [#932](https://github.com/appium/appium-espresso-driver/issues/932)

## [2.26.4](https://github.com/appium/appium-espresso-driver/compare/v2.26.3...v2.26.4) (2023-10-19)


### Miscellaneous Chores

* **deps:** bump appium-adb from 10.0.0 to 11.0.1 ([#926](https://github.com/appium/appium-espresso-driver/issues/926)) ([662bab5](https://github.com/appium/appium-espresso-driver/commit/662bab5d4ac027432957e8a336c1757b320956a3))

## [2.26.3](https://github.com/appium/appium-espresso-driver/compare/v2.26.2...v2.26.3) (2023-10-19)


### Miscellaneous Chores

* **deps-dev:** bump @types/teen_process from 2.0.1 to 2.0.2 ([#929](https://github.com/appium/appium-espresso-driver/issues/929)) ([7158f17](https://github.com/appium/appium-espresso-driver/commit/7158f17fcb36d535418070ab22d55316e6b68ba4))
* **deps-dev:** bump eslint-config-prettier from 8.10.0 to 9.0.0 ([#928](https://github.com/appium/appium-espresso-driver/issues/928)) ([21461b4](https://github.com/appium/appium-espresso-driver/commit/21461b4c7cb6fecb32d0dd96d53cf0815b132ab9))
* Use latest types ([2404b59](https://github.com/appium/appium-espresso-driver/commit/2404b59e799699ed5983f6a4092974c55ac818cc))

## [2.26.2](https://github.com/appium/appium-espresso-driver/compare/v2.26.1...v2.26.2) (2023-10-17)


### Miscellaneous Chores

* Improve type declarations ([#925](https://github.com/appium/appium-espresso-driver/issues/925)) ([bdcce0b](https://github.com/appium/appium-espresso-driver/commit/bdcce0bcdd935e2e04188063e6ef13f16183c9d3))

## [2.26.1](https://github.com/appium/appium-espresso-driver/compare/v2.26.0...v2.26.1) (2023-10-17)


### Miscellaneous Chores

* **deps-dev:** bump lint-staged from 14.0.1 to 15.0.1 ([#922](https://github.com/appium/appium-espresso-driver/issues/922)) ([0843ef7](https://github.com/appium/appium-espresso-driver/commit/0843ef7fe8a1be14a17d409de30842566e248dba))
* **deps:** bump appium-adb from 9.14.12 to 10.0.0 ([#924](https://github.com/appium/appium-espresso-driver/issues/924)) ([e449d04](https://github.com/appium/appium-espresso-driver/commit/e449d04e2261ad6c221ac579843b04f768c2346a))

## [2.26.0](https://github.com/appium/appium-espresso-driver/compare/v2.25.9...v2.26.0) (2023-10-14)


### Features

* Update android driver to v7 ([#920](https://github.com/appium/appium-espresso-driver/issues/920)) ([bcb9b6b](https://github.com/appium/appium-espresso-driver/commit/bcb9b6b917dd713bc255c15c3b6980c2264399b8))


### Miscellaneous Chores

* **deps-dev:** bump semantic-release from 20.1.3 to 22.0.5 ([#916](https://github.com/appium/appium-espresso-driver/issues/916)) ([58be850](https://github.com/appium/appium-espresso-driver/commit/58be850d13c12726230b85c5085b038a1d9afa24))

## [2.25.9](https://github.com/appium/appium-espresso-driver/compare/v2.25.8...v2.25.9) (2023-09-27)


### Bug Fixes

* signingConfigs for test apk ([#918](https://github.com/appium/appium-espresso-driver/issues/918)) ([fcdd29f](https://github.com/appium/appium-espresso-driver/commit/fcdd29f11167a044c4c176f1f2fa709ac80db905))

## [2.25.8](https://github.com/appium/appium-espresso-driver/compare/v2.25.7...v2.25.8) (2023-09-24)


### Bug Fixes

* release package ([#915](https://github.com/appium/appium-espresso-driver/issues/915)) ([bb6563b](https://github.com/appium/appium-espresso-driver/commit/bb6563bc45b740e8b6e1db3ee4ce3e0bf4398cab))

## [2.25.7](https://github.com/appium/appium-espresso-driver/compare/v2.25.6...v2.25.7) (2023-09-14)


### Miscellaneous Chores

* **deps-dev:** bump sinon from 15.2.0 to 16.0.0 ([#912](https://github.com/appium/appium-espresso-driver/issues/912)) ([e046a85](https://github.com/appium/appium-espresso-driver/commit/e046a8567533735ce7d69397e5ab35bf60a74df2))

## [2.25.6](https://github.com/appium/appium-espresso-driver/compare/v2.25.5...v2.25.6) (2023-09-03)


### Miscellaneous Chores

* modify README.md to release once ([9998e7c](https://github.com/appium/appium-espresso-driver/commit/9998e7cc9db460050442aa1ee375f93782653d48))

## [2.25.5](https://github.com/appium/appium-espresso-driver/compare/v2.25.4...v2.25.5) (2023-08-28)


### Miscellaneous Chores

* **deps-dev:** bump conventional-changelog-conventionalcommits ([#906](https://github.com/appium/appium-espresso-driver/issues/906)) ([9258a33](https://github.com/appium/appium-espresso-driver/commit/9258a33084be02d4b63ce743ff57d81d731b44bb))

## [2.25.4](https://github.com/appium/appium-espresso-driver/compare/v2.25.3...v2.25.4) (2023-08-25)


### Miscellaneous Chores

* **deps-dev:** bump semantic-release from 20.1.3 to 21.1.0 ([#904](https://github.com/appium/appium-espresso-driver/issues/904)) ([a8d0354](https://github.com/appium/appium-espresso-driver/commit/a8d03541380b6e30e927b29409e8c9ca829cada5))

## [2.25.3](https://github.com/appium/appium-espresso-driver/compare/v2.25.2...v2.25.3) (2023-08-21)


### Bug Fixes

* do not reply error message in updateSettings to follow other drivers ([#902](https://github.com/appium/appium-espresso-driver/issues/902)) ([19f02cc](https://github.com/appium/appium-espresso-driver/commit/19f02cccb30252c8bced24c3da572454caccbab5))

## [2.25.2](https://github.com/appium/appium-espresso-driver/compare/v2.25.1...v2.25.2) (2023-08-17)


### Bug Fixes

* calls this.settings in settings handling ([#901](https://github.com/appium/appium-espresso-driver/issues/901)) ([7858760](https://github.com/appium/appium-espresso-driver/commit/7858760365734c9edf0f981808cd85b3f7e80436))

## [2.25.1](https://github.com/appium/appium-espresso-driver/compare/v2.25.0...v2.25.1) (2023-08-14)


### Miscellaneous Chores

* **deps-dev:** bump lint-staged from 13.3.0 to 14.0.0 ([#899](https://github.com/appium/appium-espresso-driver/issues/899)) ([ca0048f](https://github.com/appium/appium-espresso-driver/commit/ca0048f841f8e8469ceaa69b4cfe01cc890348e8))

## [2.25.0](https://github.com/appium/appium-espresso-driver/compare/v2.24.0...v2.25.0) (2023-08-07)


### Features

* Disable screenshots and hierarchy snapshots on failures ([#895](https://github.com/appium/appium-espresso-driver/issues/895)) ([40bd4a7](https://github.com/appium/appium-espresso-driver/commit/40bd4a7074e1e11bb5778e2b323a0ef7950e58a4))

## [2.24.0](https://github.com/appium/appium-espresso-driver/compare/v2.23.5...v2.24.0) (2023-06-26)


### Features

* Add 'mobile: screenshots' extension ([#890](https://github.com/appium/appium-espresso-driver/issues/890)) ([1989c14](https://github.com/appium/appium-espresso-driver/commit/1989c14d675f6628a78b1c57dc715b7af7bec9b0))

## [2.23.5](https://github.com/appium/appium-espresso-driver/compare/v2.23.4...v2.23.5) (2023-06-23)


### Bug Fixes

* Fix the 'mobile: backgroundApp' functionality ([#889](https://github.com/appium/appium-espresso-driver/issues/889)) ([9025248](https://github.com/appium/appium-espresso-driver/commit/902524812efc3539e8cde5118dfce20ed90f416e))

## [2.23.4](https://github.com/appium/appium-espresso-driver/compare/v2.23.3...v2.23.4) (2023-06-21)


### Bug Fixes

* mobile: lock ([#887](https://github.com/appium/appium-espresso-driver/issues/887)) ([69fbf54](https://github.com/appium/appium-espresso-driver/commit/69fbf54e0e9e358898af24fc80226295bd7d8530))

## [2.23.3](https://github.com/appium/appium-espresso-driver/compare/v2.23.2...v2.23.3) (2023-06-19)


### Bug Fixes

* Add the missing wrapper for mobile: pressKey ([#886](https://github.com/appium/appium-espresso-driver/issues/886)) ([72961b5](https://github.com/appium/appium-espresso-driver/commit/72961b549b39fdb407cae2db174f0a034eb37b81))

## [2.23.2](https://github.com/appium/appium-espresso-driver/compare/v2.23.1...v2.23.2) (2023-06-07)


### Miscellaneous Chores

* **deps-dev:** bump conventional-changelog-conventionalcommits ([#884](https://github.com/appium/appium-espresso-driver/issues/884)) ([6a5f62c](https://github.com/appium/appium-espresso-driver/commit/6a5f62c278a40ae8ea2d8571bea24bbe2b46aa64))

## [2.23.1](https://github.com/appium/appium-espresso-driver/compare/v2.23.0...v2.23.1) (2023-05-24)


### Bug Fixes

* Update mobile extension name ([f570663](https://github.com/appium/appium-espresso-driver/commit/f570663bf92efcb919d947c0b9df277a12601a4a))

## [2.23.0](https://github.com/appium/appium-espresso-driver/compare/v2.22.1...v2.23.0) (2023-05-23)


### Features

* Expose several mobile commands that are available in android-driver ([#881](https://github.com/appium/appium-espresso-driver/issues/881)) ([d0d24c4](https://github.com/appium/appium-espresso-driver/commit/d0d24c46600548290e0a3aadca0f1e9e75e5ad37))

## [2.22.1](https://github.com/appium/appium-espresso-driver/compare/v2.22.0...v2.22.1) (2023-05-20)


### Bug Fixes

* error message of espresso attribute ([#876](https://github.com/appium/appium-espresso-driver/issues/876)) ([38e71fb](https://github.com/appium/appium-espresso-driver/commit/38e71fb3929f71a83953236f835150fc9968ef16))

## [2.22.0](https://github.com/appium/appium-espresso-driver/compare/v2.21.1...v2.22.0) (2023-05-11)


### Features

* remove isTransitive in compose for newer compose versions ([#875](https://github.com/appium/appium-espresso-driver/issues/875)) ([d82abda](https://github.com/appium/appium-espresso-driver/commit/d82abda466ed5703ba429e3006c90e6e0428919a))

## [2.21.1](https://github.com/appium/appium-espresso-driver/compare/v2.21.0...v2.21.1) (2023-04-20)


### Bug Fixes

* build app with Gradle 8.x ([894d7d2](https://github.com/appium/appium-espresso-driver/commit/894d7d22d65a1c3498eb066d8f2616437bc0b206))

## [2.21.0](https://github.com/appium/appium-espresso-driver/compare/v2.20.1...v2.21.0) (2023-04-18)


### Features

* Expose keyboard extensions ([#870](https://github.com/appium/appium-espresso-driver/issues/870)) ([3a91658](https://github.com/appium/appium-espresso-driver/commit/3a916581f509958f81b2ee85c63aa74c124c87fc))

## [2.20.1](https://github.com/appium/appium-espresso-driver/compare/v2.20.0...v2.20.1) (2023-04-10)


### Miscellaneous Chores

* **deps-dev:** bump rimraf from 4.4.1 to 5.0.0 ([#868](https://github.com/appium/appium-espresso-driver/issues/868)) ([67cfe30](https://github.com/appium/appium-espresso-driver/commit/67cfe30e1345cbb6ede1d975213179f074aa8151))

## [2.20.0](https://github.com/appium/appium-espresso-driver/compare/v2.19.0...v2.20.0) (2023-03-29)


### Features

* add ability to customize espresso version ([#866](https://github.com/appium/appium-espresso-driver/issues/866)) ([8b62ecb](https://github.com/appium/appium-espresso-driver/commit/8b62ecbf2be804b3fa4a41ecfa30c3d38e3942f3))

## [2.19.0](https://github.com/appium/appium-espresso-driver/compare/v2.18.1...v2.19.0) (2023-03-26)


### Features

* Expose API to Wait For UI Thread ([#864](https://github.com/appium/appium-espresso-driver/issues/864)) ([18d71f6](https://github.com/appium/appium-espresso-driver/commit/18d71f60f4c55be608f5e80ebf69e615a900e9f5))

## [2.18.1](https://github.com/appium/appium-espresso-driver/compare/v2.18.0...v2.18.1) (2023-03-22)


### Bug Fixes

* remove .js ext from build-espresso command ([d13b85d](https://github.com/appium/appium-espresso-driver/commit/d13b85da41973e321b54dbd91c7679e9ee97ba35))

## [2.18.0](https://github.com/appium/appium-espresso-driver/compare/v2.17.0...v2.18.0) (2023-03-22)


### Features

* add building espresso server command via appium command ([#858](https://github.com/appium/appium-espresso-driver/issues/858)) ([cfaad9a](https://github.com/appium/appium-espresso-driver/commit/cfaad9a9cf82679df11cc4cbf57206d4f6d55b9c))

## [2.17.0](https://github.com/appium/appium-espresso-driver/compare/v2.16.1...v2.17.0) (2023-03-13)


### Features

* add disableWindowAnimation caps ([#857](https://github.com/appium/appium-espresso-driver/issues/857)) ([eb4f60e](https://github.com/appium/appium-espresso-driver/commit/eb4f60ef65a39437c78066b388c4f7470087419f))

## [2.16.1](https://github.com/appium/appium-espresso-driver/compare/v2.16.0...v2.16.1) (2023-03-10)


### Miscellaneous Chores

* no changes since 2.16.0, but to kick a release task again ([#861](https://github.com/appium/appium-espresso-driver/issues/861)) ([ebc1084](https://github.com/appium/appium-espresso-driver/commit/ebc108436604532ea46d59eac43963d0eb803dac))

## [2.16.0](https://github.com/appium/appium-espresso-driver/compare/v2.15.4...v2.16.0) (2023-03-10)


### Features

* Update default component versions ([#860](https://github.com/appium/appium-espresso-driver/issues/860)) ([2193c25](https://github.com/appium/appium-espresso-driver/commit/2193c252cd8f975cd1e9391f594a41d70badd26b))

## [2.15.4](https://github.com/appium/appium-espresso-driver/compare/v2.15.3...v2.15.4) (2023-02-17)


### Miscellaneous Chores

* remove unused unicode caps ([#856](https://github.com/appium/appium-espresso-driver/issues/856)) ([39f66ae](https://github.com/appium/appium-espresso-driver/commit/39f66ae38320031fa6343b761b53b719f7a6a719))

## [2.15.3](https://github.com/appium/appium-espresso-driver/compare/v2.15.2...v2.15.3) (2023-02-04)


### Bug Fixes

* add scripts in the package ([f8b6e9c](https://github.com/appium/appium-espresso-driver/commit/f8b6e9cd273f4e6471986c449133d8a2c71f6217))

## [2.15.2](https://github.com/appium/appium-espresso-driver/compare/v2.15.1...v2.15.2) (2023-02-04)


### Miscellaneous Chores

* add print espresso path as a command ([#854](https://github.com/appium/appium-espresso-driver/issues/854)) ([5402b5f](https://github.com/appium/appium-espresso-driver/commit/5402b5f1ddc5e2f1555d4fe90031e3f6cbc2078d))

## [2.15.1](https://github.com/appium/appium-espresso-driver/compare/v2.15.0...v2.15.1) (2023-01-17)


### Miscellaneous Chores

* **deps-dev:** bump semantic-release from 19.0.5 to 20.0.2 ([#844](https://github.com/appium/appium-espresso-driver/issues/844)) ([3267b5e](https://github.com/appium/appium-espresso-driver/commit/3267b5e7c444dcb2bd76b9c6600e7873c81a3bb9))

## [2.15.0](https://github.com/appium/appium-espresso-driver/compare/v2.14.1...v2.15.0) (2023-01-16)


### Features

* Add swipe support in Compose mode ([#850](https://github.com/appium/appium-espresso-driver/issues/850)) ([97d2064](https://github.com/appium/appium-espresso-driver/commit/97d20643e8513dc2d8a94b2edae6110f71bb79d0))

## [2.14.1](https://github.com/appium/appium-espresso-driver/compare/v2.14.0...v2.14.1) (2023-01-15)


### Miscellaneous Chores

* Make binary compatible with java 15 ([#849](https://github.com/appium/appium-espresso-driver/issues/849)) ([3fe18cf](https://github.com/appium/appium-espresso-driver/commit/3fe18cfafe9ee9ae073fbe3fe30c128695484088))

## [2.14.0](https://github.com/appium/appium-espresso-driver/compare/v2.13.11...v2.14.0) (2023-01-13)


### Features

* Add compose element screenshot ([#847](https://github.com/appium/appium-espresso-driver/issues/847)) ([95bded7](https://github.com/appium/appium-espresso-driver/commit/95bded7e1816eb42ded501efcbca24b07b283f35))

## [2.13.11](https://github.com/appium/appium-espresso-driver/compare/v2.13.10...v2.13.11) (2023-01-13)


### Miscellaneous Chores

* **deps-dev:** bump rimraf from 3.0.2 to 4.0.4 ([#848](https://github.com/appium/appium-espresso-driver/issues/848)) ([cf06466](https://github.com/appium/appium-espresso-driver/commit/cf064663eea2b3ffd7a02e2ba5dec3bffb4f9e53))

## [2.13.10](https://github.com/appium/appium-espresso-driver/compare/v2.13.9...v2.13.10) (2023-01-12)


### Bug Fixes

* specify supported non-standard commands in newMethodMap ([578ef7c](https://github.com/appium/appium-espresso-driver/commit/578ef7c4ab1fe703f92c12799436863ebfb2df42))

## [2.13.9](https://github.com/appium/appium-espresso-driver/compare/v2.13.8...v2.13.9) (2023-01-03)


### Miscellaneous Chores

* add because in the gradle file ([#841](https://github.com/appium/appium-espresso-driver/issues/841)) ([4fe7088](https://github.com/appium/appium-espresso-driver/commit/4fe7088e280a1fc3c504d0934f80fab1132c3437))

## [2.13.8](https://github.com/appium/appium-espresso-driver/compare/v2.13.7...v2.13.8) (2022-12-03)


### Miscellaneous Chores

* **deps-dev:** bump webdriverio from 7.27.0 to 8.0.2 ([#838](https://github.com/appium/appium-espresso-driver/issues/838)) ([2b22c11](https://github.com/appium/appium-espresso-driver/commit/2b22c11a302b74fa931065d59d894dd42ff82f6f))

## [2.13.7](https://github.com/appium/appium-espresso-driver/compare/v2.13.6...v2.13.7) (2022-12-01)


### Miscellaneous Chores

* update releaserc ([#837](https://github.com/appium/appium-espresso-driver/issues/837)) ([655c333](https://github.com/appium/appium-espresso-driver/commit/655c33323f19085adc678160666ad83f5249aa31))

## [2.13.6](https://github.com/appium/appium-espresso-driver/compare/v2.13.5...v2.13.6) (2022-11-29)

## [2.13.5](https://github.com/appium/appium-espresso-driver/compare/v2.13.4...v2.13.5) (2022-11-06)

## [2.13.4](https://github.com/appium/appium-espresso-driver/compare/v2.13.3...v2.13.4) (2022-11-06)

## [1.0.0-beta.3](https://github.com/appium/appium-espresso-driver/compare/v1.0.0-beta.2...v1.0.0-beta.3) (2017-06-16)

### Changes
* Fix: 	Throws exception if element is stale (#56)
* Feature: Add text attribute to source xml (#52)
* Feature: Implemented the /element/:elementId/text endpoint (#53)
* Feature: Can match list of XPaths instead of just one (#54) 
* Feature: Added handler for /elements endpoint (#55)


## [1.0.0-beta.2](https://github.com/appium/appium-espresso-driver/compare/v1.0.0-beta.1...v1.0.0-beta.2) (2017-06-09)

### Changes
* Fix: Sanitize XML inputs. Bad characters and tag names were breaking the XML (#50)

## [1.0.0-beta.1](https://github.com/appium/appium-espresso-driver/compare/7a309d3...v1.0.0-beta.1) (2017-06-08)

### Changes
* Feature: Implemented NanoHTTPD Java server that runs inside of Android and follows the MJSONWP standard
* Feature: Implemented NodeJS driver that launches the Java server and proxies requests to that server
* Feature: Can locate elements with the selector strategies xpath, class, id, text, accessibility id
* Feature: Created /session, /status, /source, /screenshot, /back endpoints
* Feature: Added handling for every MJSONWP endpoint, return NotYetImplemented for unimplemented handlers

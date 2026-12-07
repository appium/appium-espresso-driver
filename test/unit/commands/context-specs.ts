import assert from 'node:assert/strict';
import {describe, it, beforeEach, afterEach} from 'node:test';

import sinon from 'sinon';

import {EspressoDriver} from '../../../lib/driver.js';

const sandbox = sinon.createSandbox();

describe('context commands', function () {
  let driver: EspressoDriver;
  let command: sinon.SinonStub;

  beforeEach(function () {
    driver = new EspressoDriver({} as any, false);
    command = sandbox.stub().resolves('ok');
    driver.espresso = {jwproxy: {command}} as any;
  });

  afterEach(function () {
    sandbox.restore();
  });

  it('should run web atoms on the server', async function () {
    const methodChain = [{name: 'withElement', atom: {name: 'findElement', args: ['id', 'q']}}];
    await (driver as any).execute('mobile: webAtoms', [{webviewEl: 'wv', forceJavascriptEnabled: true, methodChain}]);
    assert.deepEqual(command.firstCall.args, [
      '/appium/execute_mobile/web_atoms',
      'POST',
      {webviewEl: 'wv', forceJavascriptEnabled: true, methodChain},
    ]);
  });

  it('should route proxied commands back to the Espresso server', async function () {
    const proxyCommand = sandbox.stub().resolves('proxied');
    const proxyReqRes = sandbox.stub();
    driver.espresso = {proxyCommand, proxyReqRes} as any;
    driver.chromedriver = {} as any;
    driver.jwpProxyActive = false;

    driver.suspendChromedriverProxy();

    assert.equal(driver.chromedriver, undefined);
    assert.equal(driver.jwpProxyActive, true);
    const {proxyCommand: driverProxyCommand, proxyReqRes: driverProxyReqRes} = driver;
    assert.ok(driverProxyCommand && driverProxyReqRes);
    assert.equal(await driverProxyCommand('/url', 'GET'), 'proxied');
    assert.equal(proxyCommand.firstCall.thisValue, driver.espresso);
    await driverProxyReqRes({} as any, {} as any);
    assert.equal(proxyReqRes.firstCall.thisValue, driver.espresso);
  });
});

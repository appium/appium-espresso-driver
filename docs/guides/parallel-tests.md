---
title: Testing in Parallel
---

The Espresso driver supports running multiple sessions in parallel. This can be implemented in two ways:

* Multiple Appium server processes with a single session each
* Single Appium server process with multiple sessions (uses less resources and ensures better control over running sessions)

Note that a single device under test should only be used in one session at a time.

Within one driver process, session requests for the same ADB host, port and serial wait in
claim order. Each startup can finish before the next request replaces its session. A successful
session can therefore be short-lived. Use a separate device for each concurrent test.

Each request has 15 seconds in total to wait for earlier startups and device release. This limit
does not apply to its own startup. A request that expires in the queue cannot later stop the owner. Once
shutdown starts it runs to completion, even if the requester times out. A timeout fails the waiting
request instead of letting it use a busy device. If cleanup hangs, investigate the driver logs
and recover the device before restarting the affected server. Separate Appium processes must
coordinate access themselves.

!!! tip

    If testing in parallel is _not_ required, consider enabling the [`--session-override`](https://appium.io/docs/en/latest/reference/cli/server/)
    Appium server flag, which ensures deletion of all existing sessions when a new one is started.

## Important Capabilities

In order to avoid issues when running parallel sessions, several capabilities should be explicitly
specified in each session, and must have a unique value among all parallel sessions: 

* [`appium:udid`](../reference/capabilities.md#udid)
* [`appium:systemPort`](../reference/capabilities.md#systemport)
* [`appium:chromedriverPort`](../reference/capabilities.md#chromedriverport) - if using hybrid/webview mode

## Troubleshooting

If running tests on Jenkins, watch out for [`ProcessTreeKiller`](https://wiki.jenkins.io/display/JENKINS/ProcessTreeKiller)
when running multiple parallel test jobs on the same machine. If you are spawning simulators in one
test job, Jenkins might kill all your simulators when the first test ends - causing errors in the
remaining test jobs!

In order to avoid this, set the `BUILD_ID=dontKillMe` environment variable.

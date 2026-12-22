---
title: Settings
---

The Espresso driver exposes various settings through Appium's [Settings API](https://appium.io/docs/en/latest/guides/settings/).

## `driver`

| Type | Default |
| -- | -- |
| `string` | `espresso` |

The name of the subdriver to use for interaction with elements. Supported values are `espresso` and
`compose`.

Switching the value to `compose` enables interactions with [Jetpack Compose](https://developer.android.com/compose)-based
application user interfaces. Refer to the [Jetpack Compose guide](../guides/compose.md) for more
details.

## `elementsCacheOverflowPolicy`

| Type | Default |
| -- | -- |
| `string` | `truncate` |

What a find does if it has more matches than the elements cache holds (`1024`). Supported values are:

- `truncate`: log a warning to the device log and return only the first matches that fit the cache,
  so every returned element can be used.
- `throw`: fail the find with `invalid argument`, naming the match count, the cache limit and this setting.

Any other value is rejected with `invalid argument`. The setting is reset when the session ends.

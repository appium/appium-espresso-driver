---
title: W3C Actions
---

The Espresso driver implements the [W3C WebDriver Actions API](https://www.w3.org/TR/webdriver2/#actions)
for Android. Use it to coordinate several fingers, combine key presses with
pointer input or control how long a gesture lasts. For a single swipe on
an element, see [`mobile: swipe`](../reference/execute-methods.md#mobile-swipe).

## Input Sources

Send an `actions` array to `POST /session/{sessionId}/actions` in `NATIVE_APP`.
Give each source a unique string `id`. Use one pointer source per finger.
In a WebView, the browser driver handles actions.

| Source | Actions | Native behavior |
| --- | --- | --- |
| `pointer` | `pointerMove`, `pointerDown`, `pointerUp`, `pointerCancel`, `pause` | Tap, drag or coordinate multiple fingers. See [Pointer Types](#pointer-types) for mouse and stylus input. |
| `key` | `keyDown`, `keyUp`, `pause` | Press keys or hold a modifier during a gesture. |
| `none` | `pause` | Wait without sending an input event. |
| `wheel` | `scroll`, `pause` | Scroll a view horizontally or vertically. Android sends `ACTION_SCROLL` and the view determines how far it moves. |

## Timing a Press

This request asks the driver to hold a finger at `(100, 200)` for 400 ms. Choose a point inside
the target view.

```json
{
  "actions": [
    {
      "type": "pointer",
      "id": "finger",
      "parameters": {"pointerType": "touch"},
      "actions": [
        {"type": "pointerMove", "origin": "viewport", "x": 100, "y": 200, "duration": 0},
        {"type": "pointerDown", "button": 0},
        {"type": "pause", "duration": 400},
        {"type": "pointerUp", "button": 0}
      ]
    }
  ]
}
```

### Shared Ticks

Actions at the same index in each source share a tick. The longest pause,
move or scroll sets its duration. A move or scroll with no duration inherits
the tick duration. Use `duration: 0` to move immediately. Specify durations
in whole, nonnegative milliseconds. Actual event times can vary.

You can move the 400 ms wait to a separate `none` source. Each column is one tick.

| Source | Tick 1 | Tick 2 | Tick 3 | Tick 4 |
| --- | --- | --- | --- | --- |
| `finger` | Move to target | Press | Pause 0 ms | Lift |
| `clock` (`none`) | Pause 0 ms | Pause 0 ms | Pause 400 ms | — |

Keep the zero-duration pause on the finger. Without it, the finger lifts at
the start of tick 3, before the wait.

## Pointer Types

Some clients send `mouse` for finger gestures. By default, the driver converts
all native pointer sources to touch. Set
[`appium:useNativePointerTypes`](../reference/capabilities.md#usenativepointertypes)
to `true` when creating the session to use an Android mouse or stylus.

| Requested `parameters.pointerType` | WebDriver | Driver default | Driver with opt-in | Directly to Espresso server |
| --- | --- | --- | --- | --- |
| Omitted | Mouse | Touch | Touch | Touch |
| `touch` | Touch | Touch | Touch | Touch |
| `mouse` | Mouse | Touch | Mouse | Mouse |
| `pen` | Pen | Touch | Stylus | Stylus |

The driver treats a client-supplied `mouse` as explicit. By default it replaces
the entire `parameters` object, even for null parameters or an unknown type.
With the capability enabled, malformed parameters or an unsupported type
return HTTP 400 (`invalid argument`) before dispatch. Direct server requests
bypass the conversion and reject the same invalid parameters. The capability
does not affect key, wheel or pause sources, or WebView actions.

Use the same [button number](https://www.w3.org/TR/pointerevents/#the-button-property)
for `pointerDown` and `pointerUp`. A missing `button` defaults to 0.

- **Touch**. Use `button: 0` for a finger. Pressing another button on the
  same source keeps one contact active until the last button is released.
- **Mouse**. Move to hover, then press and move to drag. Button changes
  during a drag update the button mask on a move event.
- **Pen**. Android reports stylus hover, contact, pressure, tilt and orientation.
  It has no direct equivalent for tangential pressure or twist.

### Pen Buttons

| Input | WebDriver button | Android behavior |
| --- | --- | --- |
| Tip | 0 | Starts a stroke with `TOOL_TYPE_STYLUS`. The tip alone leaves `buttonState` at 0. |
| Barrel | 2 | Sets [`BUTTON_STYLUS_PRIMARY`](https://developer.android.com/reference/android/view/MotionEvent#BUTTON_STYLUS_PRIMARY) (32) while held. |
| Eraser | 5 | Starts a stroke with `SOURCE_STYLUS` and [`TOOL_TYPE_ERASER`](https://developer.android.com/reference/android/view/MotionEvent#TOOL_TYPE_ERASER). The eraser alone leaves `buttonState` at 0. |

Lifting the tip ends the stroke even if the barrel button stays pressed.
Moving with only the barrel button held produces hover events. Lift one end
before switching to the other. If the tip and eraser overlap, the first tool
stays active until both are released or the stroke is cancelled. The app
decides what to erase.

## Coordinates

Start with a `pointerMove` to a viewport point or a native element. Supply both
`x` and `y` in pixels for portable gestures.

| Move origin | Meaning of `x` and `y` |
| --- | --- |
| `viewport` or omitted | Absolute position from the top-left corner. Both coordinates are required. |
| Native element reference | Offsets from the element's center. Each missing offset defaults to zero. |
| `pointer` | Offsets from the pointer's current position. Each missing offset defaults to zero. |

To drag 120 pixels to the right over 400 ms, replace the finger's pause in
the first example with this move.

```json
{"type": "pointerMove", "origin": "pointer", "x": 120, "y": 0, "duration": 400}
```

On Android 8, the system can resample fast moves. For small targets, use a
slower drag, aim near the center and check the resulting view state.

Espresso resolves the center of an element at the start of the move or
scroll tick. If an earlier tick removes a Compose node, a later move to
that node can fail with `stale element reference`.

Use the standard `pressure` property for contact pressure. The Android-specific
`size` property sets [MotionEvent size](https://developer.android.com/reference/android/view/MotionEvent#getSize()).
It represents a normalized contact area, separate from WebDriver's `width` and
`height`. Use values from 0 to 1 for both `pressure` and `size`.

### Wheel Scrolling

For `scroll`, supply `x`, `y`, `deltaX` and `deltaY` in pixels. Choose a point
in a scrollable view using a viewport or element origin. This request scrolls
down. Espresso converts the deltas using Android's scroll factors.

```json
{
  "actions": [
    {
      "type": "wheel",
      "id": "wheel",
      "actions": [
        {"type": "scroll", "origin": "viewport", "x": 200, "y": 400, "deltaX": 0, "deltaY": 160, "duration": 120}
      ]
    }
  ]
}
```

## Release and Cancellation

To continue a gesture across requests, reuse the source ID and pointer type,
including on `pointerUp`. A different ID cannot release the original contact.
Use `pointerCancel` to interrupt a touch gesture. Android cancels all fingers
in the same touch stream together.

Pair each `keyDown` with a `keyUp` using the same source ID. Send
`DELETE /session/{sessionId}/actions` (Release Actions) to release held keys
and pointers. Lifting a pointer can trigger a click.

Release Actions processes held inputs in reverse press order and clears
the registered sources after a successful release.

### Rotation and Split Screen

Use screen coordinates in split screen. For example, the center of an element in the
lower pane includes the pane's vertical offset. Read the element bounds again after
rotating or resizing a window. A new press at a stored position outside the current
pane fails with `move target out of bounds`. Move into the pane before pressing again.

If Android removes the window that received a press, Espresso cancels the interrupted
contact when it can identify the lost window. Releasing the old button then has no
effect on the replacement view. Start a new gesture with a move to the new target.
A change of focus alone does not end a press. When the target is ambiguous, such as
with overlapping windows, Android can still reject the release.

## Further Reading

- [`mobile: clickAction`](../reference/execute-methods.md#mobile-clickaction) performs a single click outside an Actions sequence.
- [Native W3C Actions](../reference/endpoints.md#native-w3c-actions) lists coordinate and button defaults and validation rules.
- [Jetpack Compose Support](compose.md) explains how to locate Compose elements.
- [Hybrid Applications](hybrid.md) explains how to switch between native and WebView contexts.

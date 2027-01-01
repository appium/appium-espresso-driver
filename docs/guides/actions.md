# W3C Actions in native Android contexts

Use [WebDriver Actions](https://www.w3.org/TR/webdriver2/#actions) to coordinate
input devices in a native app. WebView actions follow the browser driver's rules.

## Supported input sources

Send an `actions` array to `POST /session/{sessionId}/actions`. Each source has a
unique string `id`. Actions at the same index run in the same tick. Use `pause`
to keep one source idle while another acts. Durations are in milliseconds.

| Source | Actions | Android use |
| --- | --- | --- |
| `pointer` | `pointerMove`, `pointerDown`, `pointerUp`, `pointerCancel`, `pause` | Tap, drag, use a stylus or coordinate several fingers |
| `key` | `keyDown`, `keyUp`, `pause` | Press keys and hold modifiers during a gesture |
| `wheel` | `scroll`, `pause` | Scroll a view horizontally or vertically |
| `none` | `pause` | Set the duration of a tick without sending an input event |

For example, tap a point inside the app. Use a different source ID for each finger.

```json
{
  "actions": [
    {
      "type": "pointer",
      "id": "finger",
      "parameters": {"pointerType": "touch"},
      "actions": [
        {"type": "pointerMove", "origin": "viewport", "x": 180, "y": 350, "duration": 0},
        {"type": "pointerDown", "button": 0},
        {"type": "pointerUp", "button": 0}
      ]
    }
  ]
}
```

## Pointer input through Appium

Reuse the same ID and pointer type across requests to continue a gesture. A
`pointerUp` with another ID cannot release the original contact.

Some clients send `mouse` for finger gestures. By default the driver converts all
pointer sources to touch, including `pen`. To use a mouse or stylus, set
[`appium:useNativePointerTypes`](../reference/capabilities.md#usenativepointertypes)
to `true` and specify the same pointer type and source ID on every request, including release.

| Requested `pointerType` | WebDriver | Appium default | Native pointer types enabled | Direct Android server request |
| --- | --- | --- | --- | --- |
| Omitted | Mouse | Finger | Finger | Finger |
| `touch` | Touch | Finger | Finger | Finger |
| `mouse` | Mouse | Finger | Mouse | Mouse |
| `pen` | Pen | Finger | Stylus | Stylus |

By default the driver replaces the entire `parameters` object, including null or
unknown types. When enabled, invalid parameters or an unsupported type return HTTP 400
before dispatch. Both modes preserve the action sequence and leave keys, wheel and
pause sources unchanged. Web contexts use the browser driver.

Use `button: 0` for the pen tip. Android reports contact through the motion action
and leaves `buttonState` at zero for the tip alone. Use `button: 2` for the barrel button. While held,
it sets [`BUTTON_STYLUS_PRIMARY`](https://developer.android.com/reference/android/view/MotionEvent#BUTTON_STYLUS_PRIMARY)
(32). Lifting the tip ends the stroke even if the barrel button stays pressed.
Moving the pen with only the barrel held produces hover events.
Use the same [button number](https://www.w3.org/TR/pointerevents/#the-button-property)
for `pointerDown` and `pointerUp`.

Use `button: 5` for the pen eraser. Android receives `SOURCE_STYLUS` with
[`TOOL_TYPE_ERASER`](https://developer.android.com/reference/android/view/MotionEvent#TOOL_TYPE_ERASER).
The eraser alone leaves `buttonState` at zero. The app decides
what to erase. Lift one end before switching to the other. If tip and eraser presses
overlap, the first tool stays active until both are released or the stroke is cancelled.

Direct requests bypass the driver conversion. The device server rejects null
parameters and unknown types with HTTP 400 (`invalid argument`).

## Coordinates and Android extensions

For portable actions, supply both `x` and `y` on every move and a `button` on
every press and release. The Android driver accepts these shortcuts for compatibility.

| Input | Behavior when omitted |
| --- | --- |
| `pointerMove` with an element origin | Each missing offset defaults to zero. Omit both to target the center. |
| `pointerMove` with `origin: "pointer"` | Each missing offset defaults to zero relative to the current position. |
| `pointerMove` with `origin: "viewport"` or no origin | Both coordinates are required. |
| `pointerDown` or `pointerUp` | A missing `button` defaults to 0. |

Use the standard `pressure` property for contact pressure. The Android-specific
`size` property sets [MotionEvent size](https://developer.android.com/reference/android/view/MotionEvent#getSize()).
It represents a normalized contact area, separate from WebDriver's `width` and
`height`. Use values from 0 to 1 for both `pressure` and `size`.

See also the [native action defaults](../reference/endpoints.md#native-w3c-actions).
For a single operation such as `mobile: clickAction` or `mobile: swipe`, see
[Execute Methods](../reference/execute-methods.md). These commands run separately
from the Actions sequence.

## Release and Android limitations

Use `DELETE /session/{sessionId}/actions` (Release Actions) to release held
inputs and clear the registered sources. A release can trigger a click. Use
`pointerCancel` to interrupt a touch gesture. A second button on a touch source
does not create a second contact. Android cancels all fingers in the same touch
stream together.

With native pointer types enabled or on the server directly, a mouse can hover before pressing and drag
while pressed. Button changes during a drag update the button mask on a move.
Keep the same pointer type when releasing a button. Stylus motion supports
pressure, tilt and orientation. Android has no direct equivalent for every
WebDriver property, including tangential pressure and twist.

### Rotation and split screen

Use screen coordinates in split screen. For example, the center of an element in the
lower pane includes the pane's vertical offset. Read the element bounds again after
rotating or resizing a window. A new press at a stored position outside the current
pane fails with `move target out of bounds`. Move into the pane before pressing again.

If Android removes the window that received a press, Espresso cancels the interrupted
contact when it can identify the lost window. Releasing the old button then has no
effect on the replacement view. Start a new gesture with a move to the new target.
A change of focus alone does not end a press. When the target is ambiguous, such as
with overlapping windows, Android can still reject the release.

## Scroll an Android view

Send this body to `POST /session/{sessionId}/actions`. Choose a point inside a scrollable view. A positive vertical delta requests scrolling down. The driver converts pixel deltas using the Android scroll factors. The receiving view decides how far it can scroll.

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

Wheel scrolls accept viewport and element origins and always require both
coordinates. Espresso resolves the element center at the move or scroll tick.
A Compose node removed by an earlier tick can become stale.

Moves and scrolls with omitted duration inherit the longest duration in that tick.
Android may resample fast moves, so aim away from view edges when testing small controls.

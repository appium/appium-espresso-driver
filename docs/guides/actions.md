# W3C Actions in native Android contexts

Use [WebDriver Actions](https://www.w3.org/TR/webdriver2/#actions) to send input from one or more devices. Give each source a unique string ID within a request. Reuse that ID and type across requests to continue a gesture. Call Release Actions to release held inputs and clear the registered sources.

## Pointer input through Appium

Some clients send `mouse` for finger gestures. By default the driver converts all
pointer sources to touch, including `pen`. To use a mouse or stylus, set
[`appium:useNativePointerTypes`](../reference/capabilities.md#usenativepointertypes)
to `true` and specify the same pointer type and source ID on every request, including release.

| `parameters.pointerType` | Default | Native pointer types enabled |
| --- | --- | --- |
| Omitted or `touch` | Finger | Finger |
| `mouse` | Finger | Mouse |
| `pen` | Finger | Stylus |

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

A second button on a touch source does not create another contact. The last button release ends the contact. Android cancels all contacts in the same touch stream together.

### Direct Espresso server requests

When testing the Android server directly, the following mappings apply before Android dispatch. Direct requests bypass the driver conversion. The server rejects `parameters: null` and unknown pointer types with HTTP 400 (`invalid argument`).

| Pointer type received by the server | Android behavior |
| --- | --- |
| Omitted or `touch` | Finger input. An omitted type defaults to touch for mobile compatibility, a departure from WebDriver's mouse default. |
| `mouse` | Hover before pressing and drag while pressed. Button changes during a drag update the button mask on a move event. |
| `pen` | Stylus hover, tip and eraser contact, barrel button, pressure, tilt and orientation. |

Direct server requests must use a consistent type for each ID across commands. For example, repeat `pointerType: "mouse"` when releasing a mouse button. Android does not expose a direct equivalent for every WebDriver property, including tangential pressure and twist.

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

Wheel scrolls accept viewport and element origins and always require both coordinates. Pointer moves also accept `"pointer"` for offsets from the source's current position. A viewport move requires both coordinates, including when the origin is omitted. For element and pointer moves, each missing offset defaults to zero. See [native action defaults](../reference/endpoints.md#native-w3c-actions).

Espresso resolves the element center at the move or scroll tick. A Compose node removed by an earlier tick can become stale.

Sources advance together by action index. A `none` source can specify a pause. Moves and scrolls with omitted duration inherit the longest duration in that tick. Android may resample fast moves, so use a target away from view edges when testing small controls.

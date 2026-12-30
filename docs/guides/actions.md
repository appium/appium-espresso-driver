# W3C Actions in native Android contexts

Use [WebDriver Actions](https://www.w3.org/TR/webdriver2/#actions) to send input from one or more devices. Give each source a unique string ID within a request. Reuse that ID and type across requests to continue a gesture. Call Release Actions to release held inputs and clear the registered sources.

## Pointer input through Appium

For stylus input, send `parameters.pointerType: "pen"` with the same source ID in every request, including the release. Clients that previously used `pen` to simulate a finger should send `touch` instead.

Use `button: 0` for the pen tip. Android reports contact through the motion action
and leaves `buttonState` at zero. Use `button: 2` for the barrel button. While held,
it sets [`BUTTON_STYLUS_PRIMARY`](https://developer.android.com/reference/android/view/MotionEvent#BUTTON_STYLUS_PRIMARY)
(32). Use the same [button number](https://www.w3.org/TR/pointerevents/#the-button-property)
for `pointerDown` and `pointerUp`.

For native `POST /actions`, the driver preserves an explicit `pointerType: "pen"`. For every other pointer source, it replaces `parameters` with `{"pointerType":"touch"}` before server validation. This keeps clients that default to `mouse` working as finger input. It also means that `parameters: null` and unknown pointer types become touch input. The driver preserves the source ID and action sequence, including pressure and duration. Key, wheel and pause sources pass through unchanged.

A second button on a touch source does not create another contact. The last button release ends the contact. Android cancels all contacts in the same touch stream together.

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

### Direct Espresso server requests

When testing the Android server directly, the following mappings apply before Android dispatch. Direct requests bypass the driver conversion. The server rejects `parameters: null` and unknown pointer types with HTTP 400 (`invalid argument`).

| Pointer type received by the server | Android behavior |
| --- | --- |
| Omitted or `touch` | Finger input. An omitted type defaults to touch for mobile compatibility, a departure from WebDriver's mouse default. |
| `mouse` | Hover before pressing and drag while pressed. Button changes during a drag update the button mask on a move event. |
| `pen` | Stylus hover and contact with pressure, tilt and orientation. |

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

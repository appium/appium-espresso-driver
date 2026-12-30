# W3C Actions in native Android contexts

Use [WebDriver Actions](https://www.w3.org/TR/webdriver2/#actions) to send input from one or more devices. Give each source a unique string ID within a request. Reuse that ID and type across requests to continue a gesture. Call Release Actions to release held inputs and clear the registered sources.

## Choose the pointer type

**For finger gestures, specify `parameters.pointerType: "touch"`.** Earlier Espresso driver versions converted all pointer input to touch. An omitted pointer type now defaults to mouse, including when a client supplies no parameters. Check the JSON sent by your client if a gesture starts producing hover events.

| Pointer type | Android behavior |
| --- | --- |
| `touch` | One contact per active source. Multiple touch sources can form a gesture. Android cancels all contacts in the same touch stream together. |
| `mouse` | Hover before pressing, drag while pressed. Primary, auxiliary, secondary, back and forward buttons contribute to the Android button state. |
| `pen` | Stylus hover and contact. Pressure, tilt and orientation are passed to Android. |

A second button on one source does not create another contact. The last button release ends the contact. Mouse button changes during a drag use the button state on a move event. Android does not expose a direct equivalent for every WebDriver property, including tangential pressure and twist. Native applications may handle different input sources differently.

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

A wheel accepts viewport and element origins. Pointer moves also accept `"pointer"` for offsets from the source's current position. Include both coordinates even when the offset is zero. Espresso resolves the element center at the move or scroll tick. A Compose node removed by an earlier tick can become stale.

Sources advance together by action index. A `none` source can specify a pause. Moves and scrolls with omitted duration inherit the longest duration in that tick. Android may resample fast moves, so use a target away from view edges when testing small controls.

# Breadcrumbs

Displays a trail behind where you have walked.

Mirrors Meteor's `Breadcrumbs` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/Breadcrumbs.java).

## What works

- A ring buffer of points filled on the tick: whenever the player moves at least
  `section-length` blocks from the last point, the new point is written, oldest out when
  `max-sections` is reached, and the world listener joins the points into line segments each
  frame.
- Changing dimension or leaving the world clears the trail, as Meteor clears on a dimension
  change. No allocation in the render loop; the buffer is a fixed array.

## Known gaps (hooks)

- None beyond the adapter taking `WorldCanvas.line` (P-32, `WorldCanvas.line` in render-webgl2):
  the segments draw as straight lines between section ends, exactly as Meteor's line mesh does.
  Where the adapter hasn't taken the line yet, the canvas fails loudly rather than drawing
  nothing.

## Testing

Walk around, fly, and swim; the trail should follow you and grow until the section cap. Change
dimension and check it clears.

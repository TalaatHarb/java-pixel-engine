# java-pixel-engine
A pixel engine made in java, including a sand box project and lots of fun. Inspired by the Java game programming series by TheCherno

## Building and running

Build with a JDK 17 or newer and Maven: `mvn clean verify`. Run a sample with
`java -jar sandbox\target\sandbox-0.0.1-SNAPSHOT-jar-with-dependencies.jar <sample>` on Windows
(use `/` instead of `\` on Unix-like systems).
The original default sample runs without an argument.

| Sample | Controls | Goal |
| --- | --- | --- |
| `blocks` | Left/right: move; up: rotate; down: soft drop; space: hard drop | Clear rows. The side panel shows the next piece, score, level, and lines; speed increases every 10 lines. |
| `pinball` | Hold left/right to activate the corresponding paddle | Hit bumpers for 10 points each. The HUD shows score and remaining balls. |
| `platformer` | Left/right: move; space: jump | Reach the green goal. The HUD shows elapsed time and falls; falling respawns you. |
| `targets` | Left-click the targets | Hit as many targets as possible in 30 seconds; the end screen shows hits, misses, and accuracy. |

Press R to restart a sample or Escape to close it. Updates receive a fixed
duration in nanoseconds. `Collision` provides rectangle and circle overlap
tests; `Motion` clips axis-aligned movement against static rectangles.

`Renderer.text` draws a transparent, scalable 5x7 pixel font. It supports
printable ASCII (lowercase is drawn uppercase) and
newlines; unsupported characters appear as `?`. `Renderer.textWidth` measures the widest line,
and `textCentered` centers text horizontally. Mouse coordinates and queued
`Mouse.pollPress()` positions are in unscaled game pixels. Button states are
available through `isButtonPressed`, including while dragging. The press queue
retains up to 1024 events; overflow drops the oldest events and logs a warning.

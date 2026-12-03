# java-pixel-engine
A pixel engine made in java, including a sand box project and lots of fun. Inspired by the Java game programming series by TheCherno

## Building and running

Build with a JDK 17 or newer and Maven: `mvn clean verify`. Run a sample with
`java -jar sandbox\target\sandbox-0.0.1-SNAPSHOT-jar-with-dependencies.jar <sample>` on Windows
(use `/` instead of `\` on Unix-like systems).
The original default sample runs without an argument.

| Sample | Controls | Goal |
| --- | --- | --- |
| `blocks` | Left/right: move; up: rotate; down: soft drop; space: hard drop | Clear rows; yellow marks count lines. Red border means game over. |
| `pinball` | Hold left/right to activate the corresponding paddle | Hit bumpers; yellow marks count hits and white dots show remaining balls. Red top means game over. |
| `platformer` | Left/right: move; space: jump | Reach the green goal; it turns yellow when reached. Falling resets the level. |

Press R to restart a sample or Escape to close it. Updates receive a fixed
duration in nanoseconds. `Collision` provides rectangle and circle overlap
tests; `Motion` clips axis-aligned movement against static rectangles.

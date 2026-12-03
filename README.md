# java-pixel-engine
[![CI](https://github.com/TalaatHarb/java-pixel-engine/actions/workflows/ci.yml/badge.svg)](https://github.com/TalaatHarb/java-pixel-engine/actions/workflows/ci.yml)

A pixel engine made in java, including a sand box project and lots of fun. Inspired by the Java game programming series by TheCherno

Step-by-step guides are in the [docs](docs/README.md) folder, starting with
[building a multi-scene game](docs/multi-scene-game.md).
## Development requirements

- **JDK 17 or newer** (bytecode targets Java 17; CI tests on 17 and 25). Lombok
  is configured as an annotation processor, so no IDE plugin is needed for
  command-line builds.
- **Maven 3.9** or newer, with internet access for the first build.
- **A display** for the tests: some tests open Swing windows. On headless Linux,
  run them with `xvfb-run -a mvn verify`.
- **For building games from the editor:** a JDK with `jpackage` (17 or newer).
  The JDK also needs its `jmods` folder or must support linking from the runtime
  (JEP 493).
  The executable type depends on the OS that runs the build (`.exe` on Windows).
- **For packaging the editor** (`scripts\package-editor.ps1`): Windows,
  PowerShell, Maven, and a JDK 17 or newer that has a `jmods` folder.
  Temurin 24 and later omit `jmods`, so use, for example, Temurin 21 or an
  Oracle JDK.

## Continuous integration and releases

- `.github/workflows/ci.yml` builds the project and runs all tests on every push
  to `master` and on every pull request, with JDK 17 and 25.
- `.github/workflows/release.yml` runs when a `v*` tag is pushed, for example
  `git tag v1.0.0 && git push origin v1.0.0`. It builds and tests the project on
  Windows, then runs `scripts\package-editor.ps1`. It publishes
  `PixelEditor-<version>-windows.zip` as a GitHub release. Tags that contain `-`
  are published as pre-releases. Running the workflow manually uploads the zip
  as a workflow artifact instead.

The portable editor needs no other installation. Unzip it and run
`PixelEditor.exe`. It bundles:

- a Java 21 runtime with `jpackage` and `jmods`;
- Maven;
- the engine libraries, which it installs into `~\.m2\repository` the first
  time you build a game;
- the sample project, which is copied to `~\PixelEditor\sample-project` when no
  project is given.

Building games with it still needs internet access the first time, so Maven can
download Groovy and the Maven plugins. To package the editor locally, run
`mvn install`, then `.\scripts\package-editor.ps1 -Version 1.0.0`. The output
is in `target\editor-package\dist`.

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
| `snake` | Arrow keys | Written entirely in Groovy (`sandbox\src\main\resources\scripts\snake.groovy`). Eat food and avoid walls and yourself. |
| `hybrid` | Arrow keys | A Java game with a Groovy component (`trail.groovy`) that draws a spark trail. |
| `sprites` | Left/right: move; space: jump | Collect the coins. Shows sprite sheet animation: idle/walk states with mirroring, spinning coins and one-shot sparkles. |
| `shooter` | Arrow keys: move; space/Z: fire; Enter: restart | Space shooter in plain Java. Everything is spawned from prefab templates (`scene.instantiate`), and a spawn listener attaches a Java behaviour per tag. |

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

### Sprites and animation

A `SpriteSheet` is an image split into a grid of `cellWidth` x `cellHeight`
cells. Load one from a classpath resource (or a file with `external = true`)
through the game's `SpriteSheetLoader`, or build one from in-memory ARGB pixels.
Get sprites with `sprite(column, row)`, `sprite(column, row, columns, rows)` for
multi-cell sprites, `sprite(index)` and `sprites(firstIndex, count)` in row-major
order, `row(row)`, or `region(x, y, width, height)` for sheets that aren't a
uniform grid.

```java
SpriteSheet sheet = new SpriteSheet("sprites/hero.png", 16, 16, false, game.getSpriteSheetLoader());
Animator animator = new Animator()
        .add("idle", Animation.fps(2, sheet.sprites(0, 2)))           // loops
        .add("walk", Animation.fps(10, sheet.row(1)))
        .add("attack", Animation.fps(12, Animation.Mode.ONCE, sheet.row(3)));
animator.play("walk");            // no-op if "walk" is already playing
animator.update(delta);           // each update, delta in nanoseconds
renderer.sprite(animator.getFrame(), x, y, 2, facingLeft, false); // 2x scale, mirrored
```

Sprite pixels are ARGB: alpha 0 is transparent and partial alpha is blended.
`Sprite.withColorKey(0xff00ff)` turns a key color transparent. Animations can
`LOOP`, play `ONCE` (holding the last frame), or `PING_PONG`, and accept
per-frame durations. `Animator` supports speed, pause/resume, `restart`, and an
`onFinished` callback for one-shot animations. A scene `Entity` with a `sprite`
or `animator` draws the current frame instead of its shape (mirrored by
`flipX`/`flipY`), and advances its animator on update; width and height still
define its bounds. Groovy scripts can use these classes directly. Sprites are
runtime state and aren't saved with editor scenes yet.

## Groovy scripting

The `game-engine-groovy` module adds `GameScript`, which runs game logic written
in Groovy. A script defines any of these optional hooks:

```groovy
SPEED = 60                          // top-level code runs on every (re)load

void reset() { x = 10 }             // variables without `def` are shared and survive reloads
void update(dt) {                   // dt is in seconds
    if (keyboard.isKeyPressed(VK_RIGHT)) x += SPEED * dt
}
void render(Renderer r) { r.fillRec((int) x, 10, 4, 4, 0xffffff) }
void onReload() { }                 // called after a successful hot reload
```

Scripts can read `game`, `input`, `keyboard`, `mouse`, `width` and `height`.
These names are read-only. Scripts also get the engine packages and the
`Keyboard`/`Mouse` constants as imports. Use one as a whole game, as
`ScriptedSwingGame` does in the sandbox, or attach several as components to a
Java game:

```java
GameScript trail = GameScript.fromResource("scripts/trail.groovy");
trail.set("player", player).attach(game).reset();
// then call trail.update(delta) and trail.render(renderer) from the game
```

`GameScript.fromFile` enables hot reload: when the file is saved, it is
recompiled during `update`. Running the sandbox from the repository root uses
the script source files, so editing `snake.groovy` while the game runs updates
it live. You can run any script as a game with
`java -jar sandbox\target\sandbox-0.0.1-SNAPSHOT-jar-with-dependencies.jar script my-game.groovy [width height scale]`.
Script errors never crash the game. A failing hook suspends the script until it
is reloaded, and a broken edit keeps the previous version running. Check
`isFailed()`/`getLastError()` for the error.

## Scenes and the editor

The engine's `scene` package provides a simple entity hierarchy: an `Entity`
has a shape (rectangle, circle or text), a position relative to its parent, a
size, a color, children and optional `Behaviour`s. `SceneIO` (in
`game-engine-groovy`) saves scenes as JSON, and `ScenePlayer` plays a copy of a
scene, attaching each entity's Groovy script as a behaviour.

`game-engine-editor` is a Swing editor (FlatLaf dark theme, ModernDocking,
RSyntaxTextArea). Start it with
`java -jar game-engine-editor\target\game-engine-editor-0.0.1-SNAPSHOT-jar-with-dependencies.jar [projectDir]`.
Without an argument it opens `game-engine-editor\sample-project` when run from
the repository root. A project folder contains `scenes\*.scene.json` and
`scripts\*.groovy`.

- **Hierarchy** (left): the entity tree. Use Add/Edit or right-click to add,
  duplicate, delete, reorder and reparent entities.
- **Scene** (center): click to select, drag or use the arrow keys to move.
  **Play** (Ctrl+P) runs a copy of the scene with its scripts; **Stop** returns
  to the unchanged scene. Saving a script while playing hot-reloads it.
- **Inspector** (right): properties of the selected entity, or the scene
  settings when nothing is selected. Attach, create or edit the entity's script.
- **Assets / Console** (bottom): project files (double-click to open scenes and
  scripts) and messages, script errors and `println` output.
- Scripts open as tabs next to the scene view, with line numbers, Groovy syntax
  highlighting and folding (Ctrl+S saves).

Each panel can be dragged elsewhere, tabbed with another panel or undocked into
its own window. The Window menu reopens closed panels and resets the layout.
Edit > Undo/Redo (Ctrl+Z/Ctrl+Y) covers scene edits.

Entity scripts can use the variables described above plus `entity` (the owning
entity) and `scene` (the running scene copy), and may define `start()`,
`update(dt)`, `render(r)`, `onTriggerEnter(other)`, `onTriggerExit(other)` and
`onDestroy()`:

```groovy
void start() { label = scene.find('Score') }
void update(dt) {
    if (keyboard.isKeyPressed(VK_RIGHT)) entity.x += 90 * dt
    if (entity.overlaps(scene.find('Coin'))) label.text = 'GOT IT'
}
```

Calling `game.stop()` from a script ends play mode.

Scripts switch scenes with `scene.load('scenes/level2.scene.json')` (a path
relative to the project) and restart the current one with `scene.reload()`.
The switch happens after the current frame: a fresh copy of the scene is loaded
and its scripts start, while `scene.state` carries over (score, lives, ...).
The sample project's **Coin Quest** (open `scenes/quest_title.scene.json` and
press Play) is a title screen, two levels and an end screen; the
[multi-scene guide](docs/multi-scene-game.md) builds it step by step.

### Components

Besides its built-in shape, an entity can hold any number of components
(`entity.addComponent(...)`, `getComponent(SpriteRenderer)`). Choose shape
`NONE` for entities drawn only by their components. The built-in types are:

| Component | Purpose |
|---|---|
| `ShapeRenderer` | Extra rectangle/circle with offset, size and color |
| `TextRenderer` | Text with offset, color and scale |
| `SpriteRenderer` | Draws one cell (`frame`, row-major) of an image sliced into `cellWidth`x`cellHeight` cells; offset, flip, scale |
| `SpriteAnimator` | Plays clips on the entity's `SpriteRenderer` |
| `ScriptComponent` | An additional Groovy script |
| `BoxCollider` | Collision box (`width`/`height` 0 = fit the entity); `trigger` boxes only report overlaps |
| `RigidBody` | Velocity and gravity, blocked by other solid `BoxCollider`s (`isGrounded()`) |

`SpriteAnimator` clips are one per line: `name: frames [@fps] [loop|once|pingpong]`,
for example `walk: 4-7 @10` or `spin: 8-10 @8 pingpong` (`#` starts a comment).
Scripts call `entity.getComponent(SpriteAnimator).play('walk')`.

When a collider overlaps a trigger collider, both entities' scripts receive
`onTriggerEnter(other)` and later `onTriggerExit(other)`. Images are loaded
through the scene's `AssetManager` (project files in the editor, classpath
resources in built games).

In the editor, the Inspector lists the selected entity's components with
**Add Component**, enable, reorder and remove controls. Hierarchy > Add Sprite
creates a sprite entity, and Assets > **Assign to Selection** puts a selected
image on the entity's `SpriteRenderer` (or a script on it). Custom components extend
`Component` and are registered with `ComponentTypes.register("Name", Name::new)`
so they can be saved and added in the editor.

### Prefabs

A prefab is a reusable entity (with its children, components and scripts)
stored as `prefabs\<name>.prefab.json`. In the editor, select an entity and use
Hierarchy > Edit > **Save as Prefab…**. In Assets, double-click a prefab to
edit it on its own, or use **Add to Scene** to place an (unlinked) copy.

Scripts create and remove entities at runtime. Spawned entities get their
scripts attached and `start()` called immediately:

```groovy
// ship.groovy
void update(dt) {
    if (keyboard.isKeyPressed(VK_SPACE)) scene.instantiate('prefabs/bullet.prefab.json', entity.x, entity.y - 8)
}
// bullet.groovy
void update(dt) { entity.y -= 220 * dt; if (entity.y < -16) entity.destroy() }
void onTriggerEnter(other) {
    if (other.tag == 'enemy') { other.destroy(); entity.destroy(); scene.state.score = (scene.state.score ?: 0) + 10 }
}
void onDestroy() { /* called once when the entity is destroyed */ }
```

- Each entity has a **Tag** (Inspector) to identify kinds of objects:
  `other.tag`, `scene.tagged('enemy')`, `scene.findTagged('player')`.
- `entity.destroy()` (or `scene.destroy(e)`) stops the entity at once and
  removes it at the end of the frame.
- `scene.state` is a map shared by all scripts during play (score, lives…).

Open `scenes\shooter.scene.json` in the sample project for a complete space
shooter (bullets, enemies, enemy bullets and explosions are prefabs). The
sandbox `shooter` sample is the same game in plain Java: its prefabs are
template entities passed to `scene.setPrefabs(...)`. Built
games package the `prefabs` folder as resources.

### Projects and release builds

**File > New Project** (Ctrl+Shift+N) creates a project in an empty or new
folder with a starter scene and player script. **File > Open Project**
(Ctrl+Shift+O) opens an existing project folder.

**Build > Build Project** (Ctrl+B) packages the project as a portable game. The
packaged editor uses its bundled Maven and JDK. When the editor runs from
source, it needs Maven on `PATH` (or `MAVEN_HOME`) and a JDK 17 or newer with
`jpackage` (`JAVA_HOME`, or the JDK running the editor). The dialog sets the game title,
version, main scene and window scale, which are saved in `project.properties`.
The editor then:

1. optionally installs the engine modules into the local Maven repository, from
   the java-pixel-engine sources or from the libraries bundled with the packaged
   editor (needed the first time or after engine changes);
2. generates a Maven project in `build\maven` that depends on `game-engine`,
   `game-engine-swing` and `game-engine-groovy` and bundles the scenes and
   scripts as resources, with a small `game.GameMain` launcher;
3. runs `mvn clean package`, which builds a fat jar and runs `jpackage` to create
   an app image with its own Java runtime (`build\maven\target\dist\<title>`;
   on Windows it contains `<title>.exe`);
4. zips the app image to `build\release\<title>-<version>-<platform>.zip`.

Unzip the archive anywhere and run the executable; no Java installation is
required. Put an `icon.ico` in the project folder to use it as the Windows
executable icon. The `build` folder is hidden from the Assets panel.

# Building a multi-scene game

This guide walks through a small game made of several scenes: a title screen,
two levels and an end screen. You will learn how scripts switch scenes, how
values such as the score and lives survive a scene change, and how to restart a
level.

The finished game, **Coin Quest**, ships with the editor's sample project
(`game-engine-editor\sample-project`). Its files all start with `quest_`, so
you can open them at any point to compare with your own.

<!-- SCREENSHOT: images/multi-scene/00-overview.png
     A collage of the four scenes while playing: title, level 1, level 2 and the "YOU WIN!" screen. -->
![Coin Quest: title, level 1, level 2 and end screen](images/multi-scene/00-overview.png)

## Contents

1. [What you will build](#1-what-you-will-build)
2. [Before you start](#2-before-you-start)
3. [How scene switching works](#3-how-scene-switching-works)
4. [Create the project](#4-create-the-project)
5. [Plan the scenes and the shared state](#5-plan-the-scenes-and-the-shared-state)
6. [The title scene](#6-the-title-scene)
7. [The first level](#7-the-first-level)
8. [The second level](#8-the-second-level)
9. [The end scene](#9-the-end-scene)
10. [Play the whole game in the editor](#10-play-the-whole-game-in-the-editor)
11. [Build a release](#11-build-a-release)
12. [Troubleshooting](#12-troubleshooting)
13. [Reference](#13-reference)
14. [Screenshot checklist](#14-screenshot-checklist)

## 1. What you will build

```
            Enter                  exit                   exit
  Title ──────────────► Level 1 ──────────► Level 2 ──────────► End ──┐
    ▲                     │  ▲                │  ▲                     │
    │                     └──┘ hazard:        └──┘ hazard:             │
    │                       restart level       restart level          │
    │                 (no lives left) ────────────────────────► End    │
    └──────────────────────────── Enter ───────────────────────────────┘
```

- **Title**: shows the game name and waits for Enter. Starting a game resets
  the score and lives.
- **Level 1 and Level 2**: move with the arrow keys and collect every coin. The
  exit turns green and leads to the next scene. Touching a red hazard costs a
  life and restarts the level; with no lives left the game ends.
- **End**: shows "YOU WIN!" or "GAME OVER" with the final score. Enter returns
  to the title.

## 2. Before you start

- Build the engine once from the repository root: `mvn clean install`. See the
  main [README](../README.md#development-requirements) for the requirements.
- Start the editor:

  ```
  java -jar game-engine-editor\target\game-engine-editor-0.0.1-SNAPSHOT-jar-with-dependencies.jar
  ```

- Know the editor basics: Hierarchy (left), Scene view (center), Inspector
  (right), Assets and Console (bottom). The main README's
  [Scenes and the editor](../README.md#scenes-and-the-editor) section has an
  overview.

## 3. How scene switching works

Each scene is a file in the project's `scenes` folder, for example
`scenes/quest_level1.scene.json`. While the game plays, any script can switch
to another scene:

```groovy
scene.load('scenes/quest_level2.scene.json')   // go to another scene
scene.reload()                                 // restart the current scene
```

What happens:

1. The request is remembered, and the current frame finishes normally.
2. After the frame, the player loads a **fresh copy** of the requested scene
   file. All entities, components and scripts start over, and `start()` runs
   for every script.
3. `scene.state` is **carried over**. It is the map scripts use for values
   shared across the whole game, such as `scene.state.score`. Everything else
   in the old scene is discarded.
4. The images (asset manager) and prefabs carry over too.

Useful properties:

| Expression | Meaning |
|---|---|
| `scene.load(path)` | Switch to the scene file at `path`, relative to the project folder, with forward slashes |
| `scene.reload()` | Load the current scene's file again (restart a level) |
| `scene.path` | The file the current scene was loaded from, e.g. `scenes/quest_level1.scene.json` |
| `scene.requestedScene` | The pending `load` request, or `null`. Use it to ignore events after you already decided to leave |
| `scene.state` | Map of shared values that survives scene changes |
| `scene.name` | The scene's display name (Inspector > Name when nothing is selected) |

> **Tip:** `scene.state` keeps everything until you clear it. Reset it at the
> start of a new game, as the title scene does below.

## 4. Create the project

1. Choose **File > New Project…** and pick an empty folder, for example
   `C:\games\coin-quest`.
2. The editor creates `scenes\main.scene.json` and `scripts\player.groovy`. You
   won't need them, so you can delete them later.
3. The player and coins use the hero sprite sheet from the sample project.
   Create a `sprites` folder in your project and copy
   `game-engine-editor\sample-project\sprites\hero.png` into it. Then click
   **Refresh** in the Assets panel.

<!-- SCREENSHOT: images/multi-scene/01-new-project.png
     The editor right after File > New Project…, with the Assets panel showing scenes/, scripts/ and sprites/hero.png. -->
![A new project in the editor](images/multi-scene/01-new-project.png)

## 5. Plan the scenes and the shared state

Decide on the scene files and the values that must survive scene changes
before building anything.

| Scene file | Scene name | Purpose |
|---|---|---|
| `scenes/quest_title.scene.json` | Title | Starts a new game |
| `scenes/quest_level1.scene.json` | Level 1 | First level |
| `scenes/quest_level2.scene.json` | Level 2 | Second level |
| `scenes/quest_end.scene.json` | The End | Win or game-over screen |

| `scene.state` key | Set by | Used by |
|---|---|---|
| `score` | title (0), exit (adds the level's coins) | level HUD, end screen |
| `lives` | title (3), player (loses one on a hazard) | level HUD, player |
| `collected` | level controller (coins taken in this level) | exit, HUD |
| `won` | exit (`true`) or player (`false`) | end screen |

Coins only count toward `score` when the player reaches the exit. If the level
restarts, the coins come back, and the player must not be paid twice for them.

You will write these scripts (in `scripts\`). Both levels share the level
scripts.

| Script | Attached to | Job |
|---|---|---|
| `quest_title.groovy` | Title > `Menu` | New game on Enter |
| `quest_level.groovy` | Level > `Level` | HUD, opens the exit |
| `quest_player.groovy` | Level > `Player` | Movement, coins, hazards |
| `quest_hazard.groovy` | Level > `Hazard N` | Patrols left and right |
| `quest_exit.groovy` | Level > `Exit` | Goes to the next scene |
| `quest_end.groovy` | The End > `Summary` | Shows the result, back to the title |

## 6. The title scene

### 6.1 Create the scene

1. Choose **File > New Scene…** and enter `quest_title`. The new scene is
   320x180 and contains a `Title` text entity.
2. Click an empty spot in the Hierarchy so nothing is selected. The Inspector
   now shows the scene settings: set **Name** to `Title` and pick a dark
   **Background**.

### 6.2 Add the entities

Use the Hierarchy's **Add ▾** menu, then set the fields in the Inspector:

| Entity | Add menu | Inspector settings |
|---|---|---|
| `Menu` | Add Empty | Holds the title script; nothing to draw |
| `Name` | Rename the existing `Title`, or Add Text | Text `COIN QUEST`, Text scale `3`, yellow, Y `50` |
| `Prompt` | Add Text | Text `PRESS ENTER TO START`, Y `110` |
| `Help` | Add Text | Text `ARROWS MOVE  ESC QUITS`, grey, Y `150` |

The X positions don't matter, because the script centers the texts.

<!-- SCREENSHOT: images/multi-scene/02-title-scene.png
     The title scene in the editor: Hierarchy with Menu, Name, Prompt, Help; the texts visible in the Scene view. -->
![The title scene in the editor](images/multi-scene/02-title-scene.png)

### 6.3 Write the title script

Select `Menu`, click **New Script…** in the Inspector, name it `quest_title`,
and replace its contents:

```groovy
// Title screen. scene.state survives scene loads, so a new game
// resets the shared values here before loading the first level.
void start() {
    ['Name', 'Prompt', 'Help'].each { centerX(scene.find(it)) }
}

void update(dt) {
    if (keyboard.consumeKeyPress(VK_ENTER) || keyboard.consumeKeyPress(VK_SPACE)) {
        scene.state.clear()
        scene.state.score = 0
        scene.state.lives = 3
        scene.load('scenes/quest_level1.scene.json')
    }
    if (keyboard.consumeKeyPress(VK_ESCAPE)) game.stop()
}

void centerX(label) {
    label.x = ((width - Renderer.textWidth(label.text, label.textScale)) / 2) as int
}
```

Save the script (Ctrl+S in the script tab) and the scene (**File > Save
Scene**).

<!-- SCREENSHOT: images/multi-scene/03-title-script.png
     The script editor tab with quest_title.groovy open (line numbers and syntax highlighting visible). -->
![The title script in the script editor](images/multi-scene/03-title-script.png)

Press **Play** (Ctrl+P) to check the centered texts. Pressing Enter now stops
with an error in the Console, because the level does not exist yet. Press
**Stop**.

## 7. The first level

### 7.1 Create the scene

**File > New Scene…** → `quest_level1`. In the scene settings, set **Name** to
`Level 1` and pick a background color. Keep the generated `Title` text entity:
the HUD uses it.

### 7.2 HUD and level controller

Add these first, so they are drawn below the player and the controller script
runs before the others. The hierarchy order is the update and draw order. Use
the ↑/↓ buttons to reorder.

| Entity | Add menu | Inspector settings |
|---|---|---|
| `Level` | Add Empty | Will hold `quest_level.groovy` |
| `Score` | Add Text | Text `SCORE 0`, X `4`, Y `4`, light yellow |
| `Lives` | Add Text | Text `LIVES 3`, Y `4`, red (the script right-aligns it) |
| `Title` | (generated) | Y `4`, grey (the script fills in the scene name and centers it) |

### 7.3 Coins

1. **Add ▾ > Add Sprite** and name it `Coin 1`. Set **Tag** to `coin`.
2. In the Assets panel select `sprites/hero.png` and click **Assign to
   Selection**. On the `SpriteRenderer`, set **frame** `8`.
3. **Add Component ▾ > SpriteAnimator**: clips `spin: 8-10 @8 pingpong`,
   initial `spin`.
4. **Add Component ▾ > BoxCollider**: offsetX `3`, offsetY `3`, width `10`,
   height `10`, **trigger** checked.
5. Duplicate the coin (**Edit > Duplicate**, Ctrl+D) three times and spread the
   copies over the level.

> **Prefab option:** after setting up the first coin, use the Hierarchy's
> **Edit ▾ > Save as Prefab…** (name `coin`). Then add more by selecting
> `prefabs/coin.prefab.json` in Assets and clicking **Add to Scene**, and reuse
> it in the second level. See the README's [Prefabs](../README.md#prefabs)
> section.

The coins need no script: the player collects them.

<!-- SCREENSHOT: images/multi-scene/04-coin-components.png
     Inspector of Coin 1: Tag "coin", SpriteRenderer (hero.png, frame 8), SpriteAnimator and a trigger BoxCollider. -->
![Coin components in the Inspector](images/multi-scene/04-coin-components.png)

### 7.4 The player

1. **Add Sprite**, name `Player`, **Tag** `player`, X `20`, Y `80`.
2. Assign `sprites/hero.png`. Keep **frame** `0`.
3. **SpriteAnimator**: clips (one per line) `idle: 0-1 @2` and `walk: 4-7 @10`,
   initial `idle`.
4. **BoxCollider**: offsetX `3`, offsetY `1`, width `10`, height `15`, trigger
   **unchecked**. Only one side of an overlap needs to be a trigger.
5. **New Script…** → `quest_player`:

```groovy
// Moves the player and reacts to what it touches: coins are collected,
// hazards cost a life and restart the level (or end the game).
speed = 90

void start() {
    animator = entity.getComponent(SpriteAnimator)
    sprite = entity.getComponent(SpriteRenderer)
}

void update(dt) {
    def dx = 0
    def dy = 0
    if (keyboard.isKeyPressed(VK_LEFT) || keyboard.isKeyPressed(VK_A)) dx -= 1
    if (keyboard.isKeyPressed(VK_RIGHT) || keyboard.isKeyPressed(VK_D)) dx += 1
    if (keyboard.isKeyPressed(VK_UP) || keyboard.isKeyPressed(VK_W)) dy -= 1
    if (keyboard.isKeyPressed(VK_DOWN) || keyboard.isKeyPressed(VK_S)) dy += 1
    entity.x = Math.max(0, Math.min(width - entity.width, entity.x + dx * speed * dt))
    entity.y = Math.max(14, Math.min(height - entity.height, entity.y + dy * speed * dt))
    animator?.play(dx != 0 || dy != 0 ? 'walk' : 'idle')
    if (dx != 0 && sprite != null) sprite.flipX = dx < 0
}

void onTriggerEnter(other) {
    if (scene.requestedScene) return   // already leaving this scene
    if (other.tag == 'coin') {
        other.destroy()
    } else if (other.tag == 'hazard') {
        scene.state.lives--
        if (scene.state.lives <= 0) {
            scene.state.won = false
            scene.load('scenes/quest_end.scene.json')
        } else {
            scene.reload()
        }
    }
}
```

`scene.reload()` restarts the level: the coins return and the player goes back
to the start, while `lives` stays lower because it lives in `scene.state`.

### 7.5 Hazards

1. **Add Rectangle**, name `Hazard 1`, **Tag** `hazard`, size `12`x`12`, red,
   placed across the player's path but away from the start position.
2. **Add Component ▾ > BoxCollider** with **trigger** checked. Width and height
   `0` mean "fit the entity".
3. **New Script…** → `quest_hazard`:

```groovy
// Patrols left and right around its starting position.
range = 36
speed = 1.6

void start() {
    baseX = entity.x
    time = entity.y / 20   // different phase for each hazard
}

void update(dt) {
    time += dt * speed
    entity.x = baseX + Math.sin(time) * range
}
```

### 7.6 The exit

1. **Add Rectangle**, name `Exit`, **Tag** `exit`, X `300`, Y `78`, size
   `12`x`24`, grey (closed).
2. **New Script…** → `quest_exit`:

```groovy
// The exit opens once every coin is collected. Touching an open exit banks
// the level's coins and loads the next scene in the list, or the end screen
// after the last level.
levels = ['scenes/quest_level1.scene.json', 'scenes/quest_level2.scene.json']

void start() {
    player = scene.findTagged('player')
}

void update(dt) {
    def open = scene.tagged('coin').isEmpty()
    if (!open || scene.requestedScene || !entity.overlaps(player)) return
    scene.state.score += scene.state.collected ?: 0
    scene.state.collected = 0
    def next = levels.indexOf(scene.path) + 1
    if (next > 0 && next < levels.size()) {
        scene.load(levels[next])
    } else {
        scene.state.won = true
        scene.load('scenes/quest_end.scene.json')
    }
}
```

The `levels` list is the only place that knows the level order. `scene.path`
tells the script which level it is in, so the same exit script works in every
level. To add a third level, append its path to the list.

The exit checks `entity.overlaps(player)` every frame instead of using a
trigger. A trigger only reports the moment the player *enters*, so a player
already standing in the doorway when the last coin is collected would be
missed.

### 7.7 Level controller

Select `Level` → **New Script…** → `quest_level`:

```groovy
// Level controller, shared by every level scene. It keeps the HUD up to date
// and opens the exit once all coins (entities tagged 'coin') are collected.
// Coins collected in this level only count once the exit is reached, so
// restarting the level with scene.reload() never counts them twice.
void start() {
    // Defaults let a level be played on its own from the editor.
    scene.state.putIfAbsent('score', 0)
    scene.state.putIfAbsent('lives', 3)
    total = scene.tagged('coin').size()
    title = scene.find('Title')
    title.text = scene.name.toUpperCase()
    title.x = ((width - Renderer.textWidth(title.text, 1)) / 2) as int
    scoreLabel = scene.find('Score')
    livesLabel = scene.find('Lives')
    exit = scene.findTagged('exit')
}

void update(dt) {
    scene.state.collected = total - scene.tagged('coin').size()
    scoreLabel.text = "SCORE ${scene.state.score + scene.state.collected}"
    livesLabel.text = "LIVES ${scene.state.lives}"
    livesLabel.x = width - 4 - Renderer.textWidth(livesLabel.text, 1)
    if (scene.state.collected == total) exit.color = 0x4fd18b
    if (keyboard.consumeKeyPress(VK_ESCAPE)) game.stop()
}
```

The `putIfAbsent` defaults matter while developing: you can open a level and
press Play directly, without going through the title screen.

Save the scene. Your hierarchy should read: `Level`, `Score`, `Lives`, `Title`,
`Coin 1`–`Coin 4`, `Hazard 1`, `Exit`, `Player`.

<!-- SCREENSHOT: images/multi-scene/05-level1-editor.png
     Level 1 open in the editor: full hierarchy on the left, the level in the Scene view, Player selected in the Inspector. -->
![Level 1 in the editor](images/multi-scene/05-level1-editor.png)

Press **Play** to test the level on its own. Collect the coins and the exit
turns green. Touching the exit then fails in the Console until Level 2 exists.

<!-- SCREENSHOT: images/multi-scene/06-level1-playing.png
     Level 1 in play mode: HUD with SCORE / LEVEL 1 / LIVES, some coins collected, the exit green. -->
![Playing level 1](images/multi-scene/06-level1-playing.png)

## 8. The second level

Levels share their scripts, so the second level is mostly a copy:

1. With Level 1 open, choose **File > Save Scene As…** and save it as
   `quest_level2.scene.json`. The editor now edits the copy.
2. In the scene settings, set **Name** to `Level 2` (the HUD shows it) and pick
   another background.
3. Make it harder: duplicate coins (up to six) and hazards (up to three) and
   rearrange them. Keep hazards away from the player's start position.
4. Save.

Nothing else is needed: `quest_exit.groovy` already lists level 2, and the
exit in the last level of the list leads to the end screen.

<!-- SCREENSHOT: images/multi-scene/07-level2-editor.png
     Level 2 in the editor with six coins and three hazards. -->
![Level 2 in the editor](images/multi-scene/07-level2-editor.png)

## 9. The end scene

1. **File > New Scene…** → `quest_end`. Set the scene **Name** to `The End`.
   Delete the generated `Title` entity.
2. Add the entities:

   | Entity | Add menu | Inspector settings |
   |---|---|---|
   | `Summary` | Add Empty | Holds `quest_end.groovy` |
   | `Result` | Add Text | Text scale `2`, Y `50` (the script sets the text and color) |
   | `Final` | Add Text | Y `90` |
   | `Prompt` | Add Text | Text `ENTER: TITLE SCREEN`, Y `130` |

3. Select `Summary` → **New Script…** → `quest_end`:

   ```groovy
   // End screen: shows the result stored in scene.state.
   void start() {
       def result = scene.find('Result')
       result.text = scene.state.won ? 'YOU WIN!' : 'GAME OVER'
       result.color = scene.state.won ? 0xf2c14e : 0xe94c4c
       scene.find('Final').text = "SCORE ${scene.state.score ?: 0}"
       ['Result', 'Final', 'Prompt'].each {
           def label = scene.find(it)
           label.x = ((width - Renderer.textWidth(label.text, label.textScale)) / 2) as int
       }
   }

   void update(dt) {
       if (keyboard.consumeKeyPress(VK_ENTER)) scene.load('scenes/quest_title.scene.json')
       if (keyboard.consumeKeyPress(VK_ESCAPE)) game.stop()
   }
   ```

4. Save.

<!-- SCREENSHOT: images/multi-scene/08-end-scene.png
     The end scene in play mode showing "YOU WIN!" and the final score. -->
![The end screen](images/multi-scene/08-end-scene.png)

## 10. Play the whole game in the editor

1. Open `scenes/quest_title.scene.json` (double-click it in Assets).
2. Press **Play** (Ctrl+P) and click the scene view to give it keyboard focus.
3. Press Enter. The Console logs `Loaded scene scenes/quest_level1.scene.json`
   for every scene change.
4. Play through both levels, lose a life on a hazard, and reach the end screen.
5. Press **Stop**. The editor returns to the scene you started from, unchanged.

<!-- SCREENSHOT: images/multi-scene/09-console-scene-loads.png
     The Console panel listing "Playing Title" and "Loaded scene ..." lines for each scene change. -->
![Scene changes in the Console](images/multi-scene/09-console-scene-loads.png)

Things to know while play-testing:

- **Save other scenes before playing.** Scenes you switch to are read from
  disk. Only the scene open in the editor is played with its unsaved changes,
  and that includes `scene.reload()` of that scene.
- Saving a script while playing reloads it in the running scene (hot reload).
- Script errors appear in the Console with the script name. Fix the script and
  save to resume it.

## 11. Build a release

1. Choose **Build > Build Project…**.
2. Set **Main scene** to `scenes/quest_title.scene.json`. This is the first
   scene the game shows.
3. Set **Game title** (e.g. `Coin Quest`), **Version** and **Window scale**,
   then click OK.

<!-- SCREENSHOT: images/multi-scene/10-build-dialog.png
     The Build Project dialog with Main scene set to scenes/quest_title.scene.json. -->
![The Build Project dialog](images/multi-scene/10-build-dialog.png)

Every scene, script, prefab and image in the project is packaged, so
`scene.load(...)` works the same in the built game. The result is a portable
folder (and zip) under `build\release`. **Build > Open Release Folder** opens it.

## 12. Troubleshooting

| Problem | Cause and fix |
|---|---|
| `Scene not found` / `Unable to read scene …` | The path is wrong. Use the path relative to the project with forward slashes, including `.scene.json`, e.g. `scenes/quest_level2.scene.json`. |
| `… this player has no scene loader` | You use `ScenePlayer` from your own Java code without a scene loader; see [Reference](#13-reference). |
| Score or lives are `null` | You started a scene directly, so the title never set them. Use defaults (`scene.state.putIfAbsent(...)`) or the `?: 0` operator. |
| Values from the last game come back | `scene.state` survives every scene change. Clear it when a new game starts (`scene.state.clear()`). |
| A hit counts twice, or two scenes are requested in one frame | Several triggers fired in the same frame. Return early when `scene.requestedScene` is set. The last `load` in a frame wins. |
| A scene draws cut off or with borders | The game window takes its size from the main scene. Give all scenes the same width and height. |
| A level change shows old edits | The target scene was not saved. Save it before playing. |

## 13. Reference

### Script API

| Call | Description |
|---|---|
| `scene.load(path)` | Switch scenes after the current frame |
| `scene.reload()` | Restart the current scene after the current frame |
| `scene.path` | Path of the current scene file (`null` for scenes not loaded from a file) |
| `scene.requestedScene` | Pending scene request or `null` |
| `scene.state` | Shared values; carried over by `load`/`reload` |
| `game.stop()` | Quit the game (in the editor: stop play mode) |

### Java API

Scene switching is implemented by `ScenePlayer` in `game-engine-groovy`. Pass
a scene loader as the fifth constructor argument:

```java
Scene first = SceneLoader.fromResources().apply("scenes/quest_title.scene.json"); // also sets its path
first.setAssets(AssetManager.resources(spriteSheetLoader));
ScenePlayer player = new ScenePlayer(first, game,
        GameScript::fromResource,        // scripts
        PrefabLoader.fromResources(),    // prefabs
        SceneLoader.fromResources());    // scenes, for scene.load(...)
player.start();
// each frame:
player.update(delta);   // switches scenes after the frame when requested
player.render(renderer);
```

Use `SceneLoader.fromDirectory(projectDir)` (or
`ScenePlayer.projectScenes(projectDir)`) to load from files instead of the
classpath. Games built by the editor already do this. Without a Groovy player,
you can implement the same flow in plain Java: after `scene.update(delta)`,
call `scene.takeRequestedScene()`. If it returns a path, load that scene and
`start()` it yourself.

## 14. Screenshot checklist

Put the images in `docs/images/multi-scene/` with these names, and they will
appear in this guide:

| File | Shows |
|---|---|
| `00-overview.png` | Collage of the four scenes while playing |
| `01-new-project.png` | A new project with `sprites/hero.png` in Assets |
| `02-title-scene.png` | The title scene in the editor |
| `03-title-script.png` | `quest_title.groovy` in the script editor |
| `04-coin-components.png` | Inspector of a coin with its components |
| `05-level1-editor.png` | Level 1 in the editor with the full hierarchy |
| `06-level1-playing.png` | Level 1 in play mode, exit open |
| `07-level2-editor.png` | Level 2 in the editor |
| `08-end-scene.png` | The end screen while playing |
| `09-console-scene-loads.png` | Console with "Loaded scene …" messages |
| `10-build-dialog.png` | Build Project dialog with the main scene set |

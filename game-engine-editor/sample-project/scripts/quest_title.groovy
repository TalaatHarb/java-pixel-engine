// Title screen of Coin Quest, the multi-scene example (see docs/multi-scene-game.md).
// scene.state survives scene loads, so a new run resets the shared values here
// before loading the first level.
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

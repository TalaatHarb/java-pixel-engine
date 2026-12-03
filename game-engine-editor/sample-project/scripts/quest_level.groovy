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

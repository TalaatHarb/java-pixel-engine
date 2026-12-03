// Runs the space shooter: spawns enemy prefabs, keeps the HUD up to date and
// restarts after game over. Scripts share the score and lives through
// scene.state; enemies, bullets and explosions are prefabs in prefabs/.
random = new Random()

void start() {
    ship = scene.findTagged('player')
    scoreLabel = scene.find('Score')
    livesLabel = scene.find('Lives')
    message = scene.find('Message')
    hint = scene.find('Hint')
    [hint, message].each { it.x = ((width - Renderer.textWidth(it.text, 1)) / 2) as int }
    restart()
}

void restart() {
    ['enemy', 'enemyBullet', 'bullet', 'effect'].each { tag -> scene.tagged(tag).each { it.destroy() } }
    scene.state.score = 0
    scene.state.lives = 3
    spawnTimer = 1.0
    elapsed = 0.0
    message.visible = false
    ship.visible = true
    ship.x = (width - 16) / 2
    ship.y = height - 32
}

void update(dt) {
    if (keyboard.consumeKeyPress(VK_ESCAPE)) game.stop()
    elapsed += dt
    hint.visible = elapsed < 4
    scoreLabel.text = "SCORE ${scene.state.score}"
    livesLabel.text = "LIVES ${Math.max(0, scene.state.lives)}"
    if (scene.state.lives <= 0) {
        message.visible = true
        if (keyboard.consumeKeyPress(VK_ENTER)) restart()
        return
    }
    spawnTimer -= dt
    if (spawnTimer <= 0) {
        // Enemies come faster as the score grows.
        spawnTimer = Math.max(0.35, 1.2 - scene.state.score / 400.0) * (0.6 + random.nextDouble() * 0.8)
        scene.instantiate('prefabs/enemy.prefab.json', 8 + random.nextInt(width - 32), -16)
    }
}

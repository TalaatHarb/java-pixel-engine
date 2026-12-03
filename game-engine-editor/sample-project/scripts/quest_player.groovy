// Moves the player and reacts to what it touches: coins are collected,
// hazards cost a life and restart the level (or end the run).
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

// The player's ship: arrows/WASD move it, Space or Z fires bullet prefabs.
// Touching an enemy or an enemy bullet costs a life; the ship then blinks
// and is invulnerable for a moment.
speed = 110
fireDelay = 0.16
cooldown = 0
invulnerable = 0

void start() {
    sprite = entity.getComponent(SpriteRenderer)
}

boolean dead() {
    scene.state.lives != null && scene.state.lives <= 0
}

void update(dt) {
    if (!entity.visible || dead()) return
    def dx = 0
    def dy = 0
    if (keyboard.isKeyPressed(VK_LEFT) || keyboard.isKeyPressed(VK_A)) dx -= 1
    if (keyboard.isKeyPressed(VK_RIGHT) || keyboard.isKeyPressed(VK_D)) dx += 1
    if (keyboard.isKeyPressed(VK_UP) || keyboard.isKeyPressed(VK_W)) dy -= 1
    if (keyboard.isKeyPressed(VK_DOWN) || keyboard.isKeyPressed(VK_S)) dy += 1
    entity.x = Math.max(0, Math.min(width - 16, entity.x + dx * speed * dt))
    entity.y = Math.max(height / 2, Math.min(height - 18, entity.y + dy * speed * dt))

    cooldown -= dt
    if ((keyboard.isKeyPressed(VK_SPACE) || keyboard.isKeyPressed(VK_Z)) && cooldown <= 0) {
        cooldown = fireDelay
        scene.instantiate('prefabs/bullet.prefab.json', entity.x, entity.y - 8)
    }
    if (invulnerable > 0) {
        invulnerable -= dt
        sprite.enabled = invulnerable <= 0 || ((invulnerable * 10) as int) % 2 == 0
    }
}

void onTriggerEnter(other) {
    if (invulnerable > 0 || !(other.tag in ['enemy', 'enemyBullet'])) return
    scene.state.lives = (scene.state.lives ?: 1) - 1
    invulnerable = 2
    if (dead()) {
        scene.instantiate('prefabs/explosion.prefab.json', entity.x, entity.y)
        entity.visible = false
        sprite.enabled = true
    }
}

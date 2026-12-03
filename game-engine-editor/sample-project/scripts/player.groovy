// Moves the player with the arrow keys or WASD and keeps it on screen.
// The SpriteAnimator component plays the "walk" or "idle" clip and the
// SpriteRenderer is flipped to face the movement direction.
// Press Escape to stop the game (the editor returns to edit mode).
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
    entity.y = Math.max(16, Math.min(height - 20 - entity.height, entity.y + dy * speed * dt))
    animator?.play(dx != 0 || dy != 0 ? 'walk' : 'idle')
    if (dx != 0 && sprite != null) sprite.flipX = dx < 0
    if (keyboard.consumeKeyPress(VK_ESCAPE)) game.stop()
}

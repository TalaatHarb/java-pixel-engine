// Explosion effect prefab: its SpriteAnimator plays once, then it removes itself.
time = 0

void update(dt) {
    time += dt
    if (time > 0.3) entity.destroy()
}

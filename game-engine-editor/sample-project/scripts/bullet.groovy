// Player bullet prefab: flies up and disappears when it hits an enemy (the
// enemy takes the damage in its own script) or leaves the screen.
speed = 220

void update(dt) {
    entity.y -= speed * dt
    if (entity.y < -16) entity.destroy()
}

void onTriggerEnter(other) {
    if (other.tag == 'enemy') entity.destroy()
}

// Enemy prefab: drifts down in a wave, shoots at the player and explodes
// after two bullet hits, adding to the shared score.
random = new Random()
hp = 2
speed = 22 + random.nextInt(20)
time = random.nextDouble() * 6
fireTimer = 1 + random.nextDouble() * 2

void start() {
    baseX = entity.x
}

void update(dt) {
    time += dt
    entity.y += speed * dt
    entity.x = Math.max(0, Math.min(width - 16, baseX + Math.sin(time * 2) * 12))
    if (entity.y > height) {
        entity.destroy()
        return
    }
    fireTimer -= dt
    if (fireTimer <= 0 && entity.y > 0 && entity.y < height / 2) {
        fireTimer = 1.5 + random.nextDouble() * 2
        scene.instantiate('prefabs/enemy_bullet.prefab.json', entity.x, entity.y + 6)
    }
}

void onTriggerEnter(other) {
    if (other.tag == 'bullet') {
        hp--
        if (hp <= 0) {
            scene.state.score = (scene.state.score ?: 0) + 10
            explode()
        }
    } else if (other.tag == 'player') {
        explode()
    }
}

void explode() {
    scene.instantiate('prefabs/explosion.prefab.json', entity.x, entity.y)
    entity.destroy()
}

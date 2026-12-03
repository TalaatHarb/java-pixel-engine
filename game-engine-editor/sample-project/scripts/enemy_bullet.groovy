// Enemy bullet prefab: aims at the player when it is spawned.
speed = 80

void start() {
    def target = scene.findTagged('player')
    double dx = 0
    double dy = 1
    if (target != null && target.visible) {
        dx = target.x - entity.x
        dy = Math.max(20, target.y - entity.y)
        double length = Math.sqrt(dx * dx + dy * dy)
        dx /= length
        dy /= length
    }
    vx = dx * speed
    vy = dy * speed
}

void update(dt) {
    entity.x += vx * dt
    entity.y += vy * dt
    if (entity.y > height || entity.x < -16 || entity.x > width) entity.destroy()
}

void onTriggerEnter(other) {
    if (other.tag == 'player') entity.destroy()
}

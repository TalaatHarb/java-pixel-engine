// Circles around its parent. Child positions are relative to the parent.
radius = 14
speed = 3
angle = 0.0

void update(dt) {
    angle += speed * dt
    def parent = entity.parent
    entity.x = parent.width / 2 + Math.cos(angle) * radius - entity.width / 2
    entity.y = parent.height / 2 + Math.sin(angle) * radius - entity.height / 2
}

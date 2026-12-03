// Patrols left and right around its starting position.
range = 36
speed = 1.6

void start() {
    baseX = entity.x
    time = entity.y / 20   // different phase for each hazard
}

void update(dt) {
    time += dt * speed
    entity.x = baseX + Math.sin(time) * range
}

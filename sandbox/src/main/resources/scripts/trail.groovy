// Spark trail component, attached to the Java "hybrid" sample.
// The Java game shares its player via GameScript.set("player", player).
// Top-level values are re-applied on every hot reload; tweak them live.
SPAWN_PER_SECOND = 90
LIFETIME = 0.6
GRAVITY = 60
COLORS = [0xffd166, 0xf78c6b, 0xef476f]
random = new Random()

void reset() {
    sparks = []
    spawnDebt = 0d
}

void update(dt) {
    spawnDebt += SPAWN_PER_SECOND * dt
    while (spawnDebt >= 1) {
        spawnDebt -= 1
        sparks << [x : player.x + player.size / 2, y: player.y + player.size / 2,
                   vx: random.nextGaussian() * 25, vy: random.nextGaussian() * 25 - 20, age: 0d]
    }
    sparks.each {
        it.x += it.vx * dt
        it.y += it.vy * dt
        it.vy += GRAVITY * dt
        it.age += dt
    }
    sparks.removeAll { it.age >= LIFETIME }
}

void render(Renderer r) {
    sparks.each {
        int color = COLORS[Math.min(COLORS.size() - 1, (int) (it.age / LIFETIME * COLORS.size()))]
        int size = it.age < LIFETIME / 2 ? 2 : 1
        r.fillRec((int) it.x, (int) it.y, size, size, color)
    }
}

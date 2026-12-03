// Bobs up and down. When the player touches it, the score goes up and the coin moves.
score = 0
time = 0.0
random = new Random()

void start() {
    player = scene.find('Player')
    label = scene.find('Score')
    baseY = entity.y
}

void update(dt) {
    time += dt
    entity.y = baseY + Math.sin(time * 4) * 3
    if (player != null && entity.overlaps(player)) {
        score++
        if (label != null) label.text = "SCORE $score"
        entity.x = 10 + random.nextInt(width - 30)
        baseY = 24 + random.nextInt(height - 64)
        println "Coin collected, score $score"
    }
}

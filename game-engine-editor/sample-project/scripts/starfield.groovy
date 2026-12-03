// Scrolling star background, drawn directly with the renderer.
random = new Random(7)
stars = (1..40).collect { [x: random.nextInt(width), y: random.nextDouble() * height, speed: 10 + random.nextInt(40)] }

void update(dt) {
    stars.each { star ->
        star.y += star.speed * dt
        if (star.y >= height) {
            star.y -= height
            star.x = random.nextInt(width)
        }
    }
}

void render(r) {
    stars.each { star ->
        boolean near = star.speed > 35
        r.fillRec(star.x as int, star.y as int, 1, near ? 2 : 1, near ? 0xc8d8ff : 0x5a6a8a)
    }
}

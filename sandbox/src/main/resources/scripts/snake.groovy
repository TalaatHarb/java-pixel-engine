// Snake: a whole game written in Groovy, run by ScriptedSwingGame.
// Variables assigned without 'def' are shared between hooks and survive hot
// reloads. Top-level values are re-applied on every reload; tweak them live.
CELL = 8
TOP = 12
STEP_TIME = 0.12
COLORS = [bg: 0x10161f, field: 0x151d2a, snake: 0x5fd35f, head: 0xb4f5b4,
          food: 0xe94c4c, text: 0xf6e7b0, dim: 0x7a8aa0]
random = new Random()

void reset() {
    cols = width.intdiv(CELL)
    rows = (height - TOP).intdiv(CELL)
    int cx = cols.intdiv(2)
    int cy = rows.intdiv(2)
    snake = [[cx, cy], [cx - 1, cy], [cx - 2, cy]]
    dir = [1, 0]
    nextDir = dir
    timer = 0d
    score = 0
    dead = false
    placeFood()
}

void placeFood() {
    def free = []
    for (x in 0..<cols) {
        for (y in 0..<rows) {
            if (!([x, y] in snake)) free << [x, y]
        }
    }
    food = free ? free[random.nextInt(free.size())] : null
}

void turn(int key, List d) {
    if ((keyboard.consumeKeyPress(key) || keyboard.isKeyPressed(key)) && d != [-dir[0], -dir[1]]) {
        nextDir = d
    }
}

void update(dt) {
    if (keyboard.consumeKeyPress(VK_ESCAPE)) { game.stop(); return }
    if (keyboard.consumeKeyPress(VK_R)) { reset(); return }
    if (dead) return
    turn(VK_LEFT, [-1, 0])
    turn(VK_RIGHT, [1, 0])
    turn(VK_UP, [0, -1])
    turn(VK_DOWN, [0, 1])
    timer += dt
    double interval = Math.max(0.05, STEP_TIME - snake.size() * 0.002)
    while (timer >= interval && !dead) {
        timer -= interval
        step()
    }
}

void step() {
    dir = nextDir
    def head = [snake[0][0] + dir[0], snake[0][1] + dir[1]]
    boolean grow = head == food
    def body = grow ? snake : snake[0..-2]
    if (head[0] < 0 || head[1] < 0 || head[0] >= cols || head[1] >= rows || head in body) {
        dead = true
        return
    }
    snake.add(0, head)
    if (grow) {
        score += 10
        placeFood()
    } else {
        snake.remove(snake.size() - 1)
    }
}

void render(Renderer r) {
    r.fillRec(0, 0, width, height, COLORS.bg)
    r.fillRec(0, TOP, cols * CELL, rows * CELL, COLORS.field)
    r.text("SCORE $score", 2, 2, COLORS.text)
    String hint = "ARROWS  R  ESC"
    r.text(hint, width - Renderer.textWidth(hint) - 2, 2, COLORS.dim)
    if (food) r.fillRec(food[0] * CELL + 1, TOP + food[1] * CELL + 1, CELL - 2, CELL - 2, COLORS.food)
    snake.eachWithIndex { cell, i ->
        r.fillRec(cell[0] * CELL + 1, TOP + cell[1] * CELL + 1, CELL - 2, CELL - 2,
                i == 0 ? COLORS.head : COLORS.snake)
    }
    if (dead) {
        int y = height.intdiv(2) - 16
        r.fillRec(0, y, width, 32, 0x000000)
        r.textCentered("GAME OVER", width.intdiv(2), y + 3, 0xe94c4c, 2)
        r.textCentered("PRESS R", width.intdiv(2), y + 21, COLORS.text, 1)
    }
}

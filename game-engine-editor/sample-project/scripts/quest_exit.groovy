// The exit opens once every coin is collected. Touching an open exit banks
// the level's coins and loads the next scene in the list, or the end screen
// after the last level.
levels = ['scenes/quest_level1.scene.json', 'scenes/quest_level2.scene.json']

void start() {
    player = scene.findTagged('player')
}

void update(dt) {
    def open = scene.tagged('coin').isEmpty()
    if (!open || scene.requestedScene || !entity.overlaps(player)) return
    scene.state.score += scene.state.collected ?: 0
    scene.state.collected = 0
    def next = levels.indexOf(scene.path) + 1
    if (next > 0 && next < levels.size()) {
        scene.load(levels[next])
    } else {
        scene.state.won = true
        scene.load('scenes/quest_end.scene.json')
    }
}

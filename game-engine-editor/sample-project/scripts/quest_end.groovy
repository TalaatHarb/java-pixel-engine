// End screen: shows the result of the run stored in scene.state.
void start() {
    def result = scene.find('Result')
    result.text = scene.state.won ? 'YOU WIN!' : 'GAME OVER'
    result.color = scene.state.won ? 0xf2c14e : 0xe94c4c
    scene.find('Final').text = "SCORE ${scene.state.score ?: 0}"
    ['Result', 'Final', 'Prompt'].each {
        def label = scene.find(it)
        label.x = ((width - Renderer.textWidth(label.text, label.textScale)) / 2) as int
    }
}

void update(dt) {
    if (keyboard.consumeKeyPress(VK_ENTER)) scene.load('scenes/quest_title.scene.json')
    if (keyboard.consumeKeyPress(VK_ESCAPE)) game.stop()
}

package net.talaatharb.gameengine.sandbox;

import java.util.List;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.physics.Collision;
import net.talaatharb.gameengine.physics.Motion;
import net.talaatharb.gameengine.physics.Motion.Rect;

public class Platformer extends SwingGame {
	private static final int SIZE = 14;
	private static final List<Rect> SOLIDS = List.of(
			new Rect(0, 220, 100, 20), new Rect(125, 220, 95, 20),
			new Rect(245, 220, 75, 20), new Rect(65, 175, 45, 8),
			new Rect(145, 150, 45, 8), new Rect(220, 115, 48, 8),
			new Rect(275, 80, 45, 8), new Rect(-10, 0, 10, 240),
			new Rect(320, 0, 10, 240));
	private double x, y, velocityY;
	private boolean grounded, won;

	public Platformer() {
		super(240, 320, 2, "Platformer");
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		x = 20;
		y = 200;
		velocityY = 0;
		grounded = false;
		won = false;
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (keyboard.consumeKeyPress(Keyboard.VK_R)) { reset(); return; }
		if (won) return;
		double seconds = delta / 1_000_000_000.0;
		double direction = (keyboard.isKeyPressed(Keyboard.VK_RIGHT) ? 1 : 0)
				- (keyboard.isKeyPressed(Keyboard.VK_LEFT) ? 1 : 0);
		if (keyboard.consumeKeyPress(Keyboard.VK_SPACE) && grounded) {
			velocityY = -260;
			grounded = false;
		}
		velocityY = Math.min(velocityY + 650 * seconds, 350);
		x += Motion.moveX(new Rect(x, y, SIZE, SIZE), direction * 105 * seconds, SOLIDS);
		double dy = velocityY * seconds;
		double actualY = Motion.moveY(new Rect(x, y, SIZE, SIZE), dy, SOLIDS);
		y += actualY;
		grounded = dy > 0 && actualY < dy;
		if (actualY != dy) velocityY = 0;
		if (y > height) reset();
		if (Collision.rectangles(x, y, SIZE, SIZE, 296, 56, 14, 24)) won = true;
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, 0x182439);
		for (Rect solid : SOLIDS)
			renderer.fillRec((int) solid.x(), (int) solid.y(), (int) solid.width(), (int) solid.height(), 0x75889d);
		renderer.fillRec(296, 56, 14, 24, won ? 0xf6e27a : 0x65e3a1);
		renderer.fillRec((int) x, (int) y, SIZE, SIZE, 0xf3b65b);
	}
}

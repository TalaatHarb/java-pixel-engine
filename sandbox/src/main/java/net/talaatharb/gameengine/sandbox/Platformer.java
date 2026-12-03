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
	private int falls;
	private long elapsed;

	public Platformer() {
		super(240, 320, 2, "Platformer");
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		falls = 0;
		elapsed = 0;
		won = false;
		respawn();
	}

	private void respawn() {
		x = 20;
		y = 200;
		velocityY = 0;
		grounded = false;
	}

	private String time() {
		long tenths = elapsed / 100_000_000L;
		return (tenths / 10) + "." + (tenths % 10);
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (keyboard.consumeKeyPress(Keyboard.VK_R)) { reset(); return; }
		if (won) return;
		elapsed += delta;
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
		if (y > height) {
			falls++;
			respawn();
		}
		if (Collision.rectangles(x, y, SIZE, SIZE, 296, 56, 14, 24)) won = true;
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, 0x182439);
		for (Rect solid : SOLIDS)
			renderer.fillRec((int) solid.x(), (int) solid.y(), (int) solid.width(), (int) solid.height(), 0x75889d);
		renderer.fillRec(296, 56, 14, 24, won ? 0xf6e27a : 0x65e3a1);
		renderer.text("GOAL", 291, 46, 0x65e3a1);
		renderer.fillRec((int) x, (int) y, SIZE, SIZE, 0xf3b65b);
		renderer.text("TIME " + time(), 8, 8, 0xf6e9bd);
		String fallsText = "FALLS " + falls;
		renderer.text(fallsText, width - 8 - Renderer.textWidth(fallsText), 8, 0xf6e9bd);
		renderer.text("ARROWS MOVE  SPACE JUMP", 8, 20, 0x91a9bf);
		if (won) {
			renderer.fillRec(60, 30, 200, 50, 0x000000);
			renderer.textCentered("YOU WIN!", width / 2, 38, 0xf6e27a, 2);
			renderer.textCentered("TIME " + time() + "  R TO PLAY AGAIN", width / 2, 62, 0xf6e9bd, 1);
		}
	}
}

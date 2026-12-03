package net.talaatharb.gameengine.sandbox;

import java.util.Random;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.input.Mouse;

public class TargetPractice extends SwingGame {
	private static final int RADIUS = 15;
	private static final long ROUND_TIME = 30_000_000_000L;
	private final Random random;
	private int targetX, targetY, score, misses;
	private long remaining;

	public TargetPractice() {
		this(new Random());
	}

	TargetPractice(Random random) {
		super(200, 320, 2, "Target Practice");
		this.random = random;
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		score = 0;
		misses = 0;
		remaining = ROUND_TIME;
		newTarget();
	}

	private void newTarget() {
		targetX = RADIUS + random.nextInt(width - 2 * RADIUS);
		targetY = 45 + RADIUS + random.nextInt(height - 45 - 2 * RADIUS);
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		Mouse mouse = input.getMouse();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (keyboard.consumeKeyPress(Keyboard.VK_R)) {
			while (mouse.pollPress() != null) { }
			reset();
			return;
		}
		remaining = Math.max(0, remaining - delta);
		Mouse.Press press;
		while ((press = mouse.pollPress()) != null) {
			if (remaining > 0 && press.button() == Mouse.LEFT) {
				long dx = (long) press.x() - targetX;
				long dy = (long) press.y() - targetY;
				if (Math.abs(dx) <= RADIUS && Math.abs(dy) <= RADIUS
						&& dx * dx + dy * dy <= RADIUS * RADIUS) {
					score++;
					newTarget();
				} else {
					misses++;
				}
			}
		}
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, 0x182439);
		renderer.text("SCORE " + score, 8, 8, 0xf6e9bd);
		String time = "TIME " + ((remaining + 999_999_999L) / 1_000_000_000L);
		renderer.text(time, width - 8 - Renderer.textWidth(time), 8, remaining <= 5_000_000_000L ? 0xe94c4c : 0xf6e9bd);
		if (remaining > 0) {
			renderer.textCentered("CLICK THE TARGETS!", width / 2, 25, 0x91a9bf, 1);
			renderer.fillCircle(targetX, targetY, RADIUS, 0xe26681);
			renderer.fillCircle(targetX, targetY, 8, 0xf6e9bd);
			renderer.fillCircle(targetX, targetY, 3, 0xe26681);
		} else {
			int shots = score + misses;
			int accuracy = shots == 0 ? 0 : Math.round(100f * score / shots);
			renderer.textCentered("TIME UP!", width / 2, 70, 0xf6e9bd, 2);
			renderer.textCentered("HITS " + score + "  MISSES " + misses + "  ACCURACY " + accuracy + "%",
					width / 2, 100, 0x91a9bf, 1);
			renderer.textCentered("PRESS R TO RESTART", width / 2, 120, 0xf6e9bd, 1);
		}
	}
}

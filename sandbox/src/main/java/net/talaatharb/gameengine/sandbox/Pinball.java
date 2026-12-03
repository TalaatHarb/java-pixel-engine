package net.talaatharb.gameengine.sandbox;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.physics.Collision;

public class Pinball extends SwingGame {
	private static final int RADIUS = 5;
	private static final int[][] BUMPERS = {{70, 90, 14}, {130, 75, 14}, {100, 140, 16}};
	private double x, y, vx, vy;
	private int balls, score;
	private boolean left, right, gameOver;

	public Pinball() {
		super(300, 200, 2, "Pinball");
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		balls = 3;
		score = 0;
		gameOver = false;
		serve();
	}

	private void serve() {
		x = 165;
		y = 200;
		vx = -65;
		vy = -220;
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (keyboard.consumeKeyPress(Keyboard.VK_R)) { reset(); return; }
		left = keyboard.isKeyPressed(Keyboard.VK_LEFT);
		right = keyboard.isKeyPressed(Keyboard.VK_RIGHT);
		if (gameOver) return;
		// Substeps keep the fast ball from skipping thin paddles.
		double dt = delta / 1_000_000_000.0 / 4;
		for (int step = 0; step < 4; step++) {
			vy = Math.min(vy + 230 * dt, 280);
			x += vx * dt;
			y += vy * dt;
			if (x < RADIUS + 5) { x = RADIUS + 5; vx = Math.abs(vx); }
			if (x > width - RADIUS - 5) { x = width - RADIUS - 5; vx = -Math.abs(vx); }
			if (y < RADIUS + 5) { y = RADIUS + 5; vy = Math.abs(vy); }
			for (int[] bumper : BUMPERS) bounceBumper(bumper);
			if (vy > 0) {
				if (left && Collision.circleRectangle(x, y, RADIUS, 30, 260, 55, 8)) {
					y = 260 - RADIUS;
					vy = -235;
					vx = 70;
				} else if (right && Collision.circleRectangle(x, y, RADIUS, 115, 260, 55, 8)) {
					y = 260 - RADIUS;
					vy = -235;
					vx = -70;
				}
			}
			if (y > height + RADIUS) {
				if (--balls == 0) gameOver = true;
				else serve();
				break;
			}
		}
	}

	private void bounceBumper(int[] bumper) {
		if (!Collision.circles(x, y, RADIUS, bumper[0], bumper[1], bumper[2])) return;
		double dx = x - bumper[0], dy = y - bumper[1];
		double length = Math.hypot(dx, dy);
		if (length == 0) { dx = 0; dy = -1; length = 1; }
		double nx = dx / length, ny = dy / length;
		x = bumper[0] + nx * (bumper[2] + RADIUS);
		y = bumper[1] + ny * (bumper[2] + RADIUS);
		double incoming = vx * nx + vy * ny;
		if (incoming < 0) {
			vx -= 2 * incoming * nx;
			vy -= 2 * incoming * ny;
			score += 10;
		}
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, 0x101b30);
		renderer.fillRec(0, 0, 5, height, 0x698299);
		renderer.fillRec(width - 5, 0, 5, height, 0x698299);
		renderer.fillRec(0, 0, width, 5, gameOver ? 0xe94c4c : 0x698299);
		for (int[] bumper : BUMPERS) renderer.fillCircle(bumper[0], bumper[1], bumper[2], 0xe26681);
		renderer.fillRec(30, 260, 55, 8, left ? 0x73ecaa : 0x596a79);
		renderer.fillRec(115, 260, 55, 8, right ? 0x73ecaa : 0x596a79);
		if (!gameOver) renderer.fillCircle((int) x, (int) y, RADIUS, 0xf6e9bd);
		renderer.text("SCORE " + score, 10, 10, 0xf3d54e);
		String ballsText = "BALLS " + balls;
		renderer.text(ballsText, width - 10 - Renderer.textWidth(ballsText), 10, 0xf6e9bd);
		renderer.textCentered("LEFT/RIGHT: FLIPPERS", width / 2, height - 14, 0x91a9bf, 1);
		if (gameOver) {
			renderer.fillRec(20, 180, width - 40, 50, 0x000000);
			renderer.textCentered("GAME OVER", width / 2, 188, 0xe94c4c, 2);
			renderer.textCentered("PRESS R TO RESTART", width / 2, 212, 0xf6e9bd, 1);
		}
	}
}

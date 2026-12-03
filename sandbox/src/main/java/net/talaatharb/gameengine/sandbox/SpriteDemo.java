package net.talaatharb.gameengine.sandbox;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Animation;
import net.talaatharb.gameengine.graphics.Animation.Mode;
import net.talaatharb.gameengine.graphics.Animator;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.graphics.SpriteSheet;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;

/** Animated sprites from a sprite sheet: walk/idle states, spinning coins and one-shot sparkles. */
public class SpriteDemo extends SwingGame {
	static final String SHEET = "sprites/hero.png";
	static final int CELL = 16;
	static final int GROUND = 120;
	private static final int[][] COINS = { { 40, 104 }, { 64, 104 }, { 96, 76 }, { 128, 104 },
			{ 160, 76 }, { 184, 104 }, { 208, 76 }, { 232, 104 } };

	private SpriteSheet sheet;
	private Animation coinSpin;
	private Animation sparkle;
	private Scene scene;
	private Entity hero;
	private final List<Entity> coins = new ArrayList<>();
	private double velocityY;
	private int collected;

	public SpriteDemo() {
		super(144, 256, 3, "Sprites");
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		if (sheet == null) {
			try {
				// 16x16 cells: row 0 idle, row 1 walk, row 2 coin, row 3 sparkle
				sheet = new SpriteSheet(SHEET, CELL, false, spriteSheetLoader);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			coinSpin = Animation.fps(8, Mode.PING_PONG, sheet.sprites(8, 3));
			sparkle = Animation.fps(12, Mode.ONCE, sheet.row(3));
		}
		scene = new Scene();
		scene.setWidth(width);
		scene.setHeight(height);
		scene.setBackground(0x1d2b45);

		Entity ground = scene.add(new Entity("Ground", Shape.RECTANGLE));
		ground.setY(GROUND);
		ground.setWidth(width);
		ground.setHeight(height - GROUND);
		ground.setColor(0x4c6b3c);

		coins.clear();
		for (int i = 0; i < COINS.length; i++) {
			Entity coin = scene.add(new Entity("Coin " + (i + 1), Shape.RECTANGLE));
			coin.setX(COINS[i][0]);
			coin.setY(COINS[i][1]);
			Animator spin = new Animator(coinSpin);
			spin.setTime(i * 45_000_000L); // desynchronize the coins
			coin.setAnimator(spin);
			coins.add(coin);
		}

		hero = scene.add(new Entity("Hero", Shape.RECTANGLE));
		hero.setX(8);
		hero.setY(GROUND - CELL);
		hero.setAnimator(new Animator()
				.add("idle", Animation.fps(2, sheet.sprites(0, 2)))
				.add("walk", Animation.fps(10, sheet.row(1))));
		velocityY = 0;
		collected = 0;
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (keyboard.consumeKeyPress(Keyboard.VK_R)) { reset(); return; }
		double seconds = delta / 1_000_000_000.0;
		int direction = (keyboard.isKeyPressed(Keyboard.VK_RIGHT) ? 1 : 0)
				- (keyboard.isKeyPressed(Keyboard.VK_LEFT) ? 1 : 0);
		boolean grounded = hero.getY() >= GROUND - CELL;
		if (keyboard.consumeKeyPress(Keyboard.VK_SPACE) && grounded) velocityY = -230;
		velocityY += 650 * seconds;
		hero.setX(Math.max(0, Math.min(width - CELL, hero.getX() + direction * 75 * seconds)));
		hero.setY(Math.min(GROUND - CELL, hero.getY() + velocityY * seconds));
		if (hero.getY() >= GROUND - CELL) velocityY = 0;

		hero.getAnimator().play(direction == 0 ? "idle" : "walk");
		if (direction != 0) hero.setFlipX(direction < 0);

		for (Entity coin : List.copyOf(coins)) {
			if (hero.overlaps(coin)) collect(coin);
		}
		scene.update(delta);
	}

	private void collect(Entity coin) {
		coins.remove(coin);
		coin.detach();
		collected++;
		Entity burst = scene.add(new Entity("Sparkle", Shape.RECTANGLE));
		burst.setX(coin.getX());
		burst.setY(coin.getY());
		Animator animator = new Animator(sparkle);
		animator.setOnFinished(burst::detach);
		burst.setAnimator(animator);
	}

	@Override
	public void render(Renderer renderer) {
		scene.render(renderer);
		renderer.text("COINS " + collected + "/" + COINS.length, 8, 8, 0xf6e27a);
		renderer.text("ARROWS MOVE  SPACE JUMP", 8, 20, 0x91a9bf);
		if (coins.isEmpty()) {
			renderer.textCentered("ALL COINS!", width / 2, 48, 0xf6e27a, 2);
			renderer.textCentered("R TO PLAY AGAIN", width / 2, 68, 0xf6e9bd, 1);
		}
	}

	Entity hero() {
		return hero;
	}

	Scene scene() {
		return scene;
	}

	int collected() {
		return collected;
	}
}

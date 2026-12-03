package net.talaatharb.gameengine.sandbox;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.Random;

import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Input;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.input.Mouse;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scripting.GameScript;

class SampleTests {
	private static final long STEP = 1_000_000_000L / 60;

	private static class Keys extends Keyboard {
		void down(int key) { setKeyDown(key, true); }
		void up(int key) { setKeyDown(key, false); }
		void tap(int key) { down(key); up(key); }
		@Override public void release() { clearKeys(); }
	}

	private static class TestInput extends Input {
		TestInput(Keys keys) { keyboard = keys; }
		TestInput(Keys keys, Mouse mouse) { keyboard = keys; this.mouse = mouse; }
		@Override public void release() { keyboard.release(); if (mouse != null) mouse.release(); }
	}

	private static class TestMouse extends Mouse {
		TestMouse() { super(2); }
		void click(int button, int x, int y) {
			pressButton(button, x * scale, y * scale);
			releaseButton(button, x * scale, y * scale);
		}
		void move(int x, int y) { setPosition(x * scale, y * scale); }
		@Override public void release() { clearButtons(); clearPresses(); }
	}

	private static class TestRenderer extends Renderer {
		TestRenderer(int width, int height) {
			super(width, height);
			pixels = new int[width * height];
		}
		int pixel(int x, int y) { return pixels[y * width + x]; }
	}

	@Test
	void blocksHardDropAndRestart() {
		Keys keys = new Keys();
		FallingBlocks game = new FallingBlocks() {{
			input = new TestInput(keys);
			reset();
		}};
		TestRenderer renderer = new TestRenderer(260, 304);
		keys.tap(Keyboard.VK_SPACE);
		game.update(STEP);
		game.render(renderer);
		boolean bottomOccupied = false;
		for (int x = 20; x < 160; x++) {
			if (renderer.pixel(x, 12 + 19 * 14 + 2) != 0x151b27) bottomOccupied = true;
		}
		assertTrue(bottomOccupied);
		for (int i = 0; i < 80; i++) {
			keys.tap(Keyboard.VK_SPACE);
			game.update(STEP);
		}
		game.render(renderer);
		assertEquals(0xe94c4c, renderer.pixel(18, 10));
		keys.tap(Keyboard.VK_R);
		game.update(STEP);
		game.render(renderer);
		assertEquals(0x747c8a, renderer.pixel(18, 10));
	}

	@Test
	void blocksPreviewCentersEveryPieceInItsBox() {
		final int boxX = 172, boxY = 24, boxW = 76, boxH = 44, background = 0x1f2737;
		for (int kind = 0; kind < 7; kind++) {
			final int fixedKind = kind;
			Keys keys = new Keys();
			Random fixed = new Random() {
				@Override public int nextInt(int bound) { return fixedKind; }
			};
			FallingBlocks game = new FallingBlocks(fixed) {{
				input = new TestInput(keys);
				reset();
			}};
			TestRenderer renderer = new TestRenderer(260, 304);
			game.render(renderer);
			int minX = Integer.MAX_VALUE, maxX = -1, minY = Integer.MAX_VALUE, maxY = -1, lit = 0;
			for (int y = boxY; y < boxY + boxH; y++) {
				for (int x = boxX; x < boxX + boxW; x++) {
					if (renderer.pixel(x, y) == background) continue;
					lit++;
					minX = Math.min(minX, x);
					maxX = Math.max(maxX, x);
					minY = Math.min(minY, y);
					maxY = Math.max(maxY, y);
				}
			}
			assertEquals(4 * 10 * 10, lit, "kind " + kind);
			int left = minX - boxX, right = boxX + boxW - 1 - maxX;
			int top = minY - boxY, bottom = boxY + boxH - 1 - maxY;
			assertTrue(Math.abs(left - right) <= 1, "horizontal centering for kind " + kind);
			assertTrue(Math.abs(top - bottom) <= 1, "vertical centering for kind " + kind);
		}
	}

	@Test
	void pinballLosesBallsAndRestarts() {
		Keys keys = new Keys();
		Pinball game = new Pinball() {{
			input = new TestInput(keys);
			reset();
		}};
		TestRenderer renderer = new TestRenderer(200, 300);
		for (int i = 0; i < 6000; i++) game.update(STEP);
		game.render(renderer);
		assertEquals(0xe94c4c, renderer.pixel(100, 0));
		keys.tap(Keyboard.VK_R);
		game.update(STEP);
		game.render(renderer);
		assertEquals(0x698299, renderer.pixel(100, 0));
	}

	@Test
	void platformerMovesJumpsAndResets() {
		Keys keys = new Keys();
		Platformer game = new Platformer() {{
			input = new TestInput(keys);
			reset();
		}};
		TestRenderer renderer = new TestRenderer(320, 240);
		for (int i = 0; i < 20; i++) game.update(STEP);
		keys.down(Keyboard.VK_RIGHT);
		for (int i = 0; i < 10; i++) game.update(STEP);
		keys.up(Keyboard.VK_RIGHT);
		game.render(renderer);
		assertEquals(0xf3b65b, renderer.pixel(38, 207));
		keys.tap(Keyboard.VK_SPACE);
		for (int i = 0; i < 10; i++) game.update(STEP);
		game.render(renderer);
		assertEquals(0xf3b65b, renderer.pixel(38, 175));
		keys.tap(Keyboard.VK_R);
		game.update(STEP);
		game.render(renderer);
		assertEquals(0xf3b65b, renderer.pixel(20, 200));
	}

	@Test
	void targetPracticeScoresClickPositionAndRestartsAfterTimeout() {
		Keys keys = new Keys();
		TestMouse mouse = new TestMouse();
		Random fixed = new Random() {
			@Override public int nextInt(int bound) { return 0; }
		};
		TargetPractice game = new TargetPractice(fixed) {{
			input = new TestInput(keys, mouse);
			reset();
		}};
		TestRenderer renderer = new TestRenderer(320, 200);
		game.render(renderer);
		assertEquals(0xf6e9bd, renderer.pixel(45, 8)); // top row of score 0
		mouse.click(Mouse.RIGHT, 15, 60);
		game.update(STEP);
		game.render(renderer);
		assertEquals(0xf6e9bd, renderer.pixel(45, 8));
		mouse.click(Mouse.LEFT, 15, 60);
		mouse.move(300, 190);
		game.update(STEP);
		game.render(renderer);
		assertEquals(0x182439, renderer.pixel(45, 8)); // top row of score 1
		game.update(30_000_000_000L);
		game.render(renderer);
		assertTrue(hasColor(renderer, 0, 70, 320, 86, 0xf6e9bd)); // "TIME UP!"
		keys.tap(Keyboard.VK_R);
		game.update(STEP);
		game.render(renderer);
		assertEquals(0xf6e9bd, renderer.pixel(45, 8));
		assertFalse(hasColor(renderer, 0, 70, 320, 86, 0xf6e9bd));
	}

	@Test
	void snakeScriptRunsAsWholeGame() {
		Keys keys = new Keys();
		GameScript script = GameScript.fromResource("scripts/snake.groovy");
		ScriptedSwingGame game = new ScriptedSwingGame(script, 240, 188, 3, "snake") {{
			input = new TestInput(keys);
			startScript();
		}};
		TestRenderer renderer = new TestRenderer(240, 188);
		game.render(renderer);
		assertFalse(script.isFailed(), () -> String.valueOf(script.getLastError()));
		assertEquals(0x151d2a, renderer.pixel(0, 80));
		for (int i = 0; i < 240; i++) game.update(STEP); // runs into the right wall
		game.render(renderer);
		assertFalse(script.isFailed(), () -> String.valueOf(script.getLastError()));
		assertEquals(0x000000, renderer.pixel(0, 80)); // game-over band
		keys.tap(Keyboard.VK_R);
		game.update(STEP);
		game.render(renderer);
		assertEquals(0x151d2a, renderer.pixel(0, 80));
	}

	@Test
	void hybridScriptComponentFollowsJavaPlayer() {
		Keys keys = new Keys();
		GameScript trail = GameScript.fromResource("scripts/trail.groovy");
		HybridDemo game = new HybridDemo(java.util.List.of(trail)) {{
			input = new TestInput(keys);
			reset();
		}};
		keys.down(Keyboard.VK_RIGHT);
		for (int i = 0; i < 30; i++) game.update(STEP);
		TestRenderer renderer = new TestRenderer(320, 180);
		game.render(renderer);
		assertFalse(trail.isFailed(), () -> String.valueOf(trail.getLastError()));
		int px = (int) game.player().x;
		assertTrue(px > 160);
		assertTrue(hasColor(renderer, px - 40, 50, px + 10, 120, 0xffd166)
				|| hasColor(renderer, px - 40, 50, px + 10, 120, 0xf78c6b));
	}

	@Test
	void spriteDemoAnimatesHeroAndCollectsCoinsWithSparkles() {
		Keys keys = new Keys();
		SpriteDemo game = new SpriteDemo() {{
			input = new TestInput(keys);
			spriteSheetLoader = new net.talaatharb.gameengine.graphics.AWTSpriteSheetLoader();
			reset();
		}};
		assertEquals("idle", game.hero().getAnimator().getCurrentName());
		keys.down(Keyboard.VK_RIGHT);
		for (int i = 0; i < 30; i++) game.update(STEP);
		keys.up(Keyboard.VK_RIGHT);
		assertEquals("walk", game.hero().getAnimator().getCurrentName());
		assertFalse(game.hero().isFlipX());
		assertEquals(1, game.collected());
		assertNotNull(game.scene().find("Sparkle"));
		assertNull(game.scene().find("Coin 1"));

		for (int i = 0; i < 30; i++) game.update(STEP);
		assertEquals("idle", game.hero().getAnimator().getCurrentName());
		assertNull(game.scene().find("Sparkle"), "one-shot sparkle removes itself when finished");
		keys.down(Keyboard.VK_LEFT);
		game.update(STEP);
		assertTrue(game.hero().isFlipX());

		TestRenderer renderer = new TestRenderer(256, 144);
		game.render(renderer);
		int heroX = (int) game.hero().getX(), heroY = (int) game.hero().getY();
		assertTrue(hasColor(renderer, heroX, heroY, heroX + 16, heroY + 16, 0x3e7cb1), "hero shirt drawn");
		assertTrue(hasColor(renderer, 64, 104, 80, 120, 0xf6c945), "coin drawn");
		assertEquals(0x1d2b45, renderer.pixel(heroX, heroY), "sprite transparency shows the background");

		keys.tap(Keyboard.VK_R);
		game.update(STEP);
		assertEquals(0, game.collected());
		assertNotNull(game.scene().find("Coin 1"));
	}

	@Test
	void spaceShooterFiresBulletPrefabsThatDestroyEnemies() {
		Keys keys = new Keys();
		Random fixed = new Random() {
			@Override public double nextDouble() { return 0; } // enemies spawn at the far left
		};
		SpaceShooter game = new SpaceShooter(fixed) {{
			input = new TestInput(keys);
			spriteSheetLoader = new net.talaatharb.gameengine.graphics.AWTSpriteSheetLoader();
			reset();
		}};
		Entity ship = game.ship();
		assertEquals(ship, game.scene().findTagged("player"), "the ship is a prefab instance");
		game.scene().instantiate(SpaceShooter.ENEMY, ship.getX(), ship.getY() - 80);
		keys.down(Keyboard.VK_SPACE);
		boolean exploded = false;
		for (int i = 0; i < 120 && game.score() == 0; i++) {
			game.update(STEP);
			exploded |= !game.scene().tagged("effect").isEmpty();
		}
		keys.up(Keyboard.VK_SPACE);
		assertEquals(10, game.score(), "two bullet hits destroy an enemy");
		assertTrue(game.shotsFired() > 1);
		assertTrue(exploded, "a destroyed enemy spawns an explosion prefab");

		TestRenderer renderer = new TestRenderer(SpaceShooter.WIDTH, SpaceShooter.HEIGHT);
		game.render(renderer);
		int sx = (int) ship.getX(), sy = (int) ship.getY();
		assertFalse(hasOnly(renderer, sx, sy, sx + 16, sy + 16, 0x0b0e1a), "ship sprite drawn");

		for (int i = 0; i < 60; i++) game.update(STEP);
		assertTrue(game.scene().tagged("bullet").isEmpty(), "bullets leave the screen and are destroyed");
		assertTrue(game.scene().tagged("effect").isEmpty(), "explosions remove themselves");

		for (int i = 0; i < 3 && !game.isGameOver(); i++) {
			game.scene().instantiate(SpaceShooter.ENEMY_BULLET, ship.getX(), ship.getY());
			for (int j = 0; j < 130; j++) game.update(STEP); // outlast the invulnerability
		}
		assertTrue(game.isGameOver(), "enemy bullets cost lives");
		assertEquals(0, game.lives());
		assertTrue(ship.isDestroyed());
		keys.tap(Keyboard.VK_ENTER);
		game.update(STEP);
		assertFalse(game.isGameOver());
		assertEquals(0, game.score());
		assertNotSame(ship, game.ship());
	}

	private static boolean hasOnly(TestRenderer renderer, int x0, int y0, int x1, int y1, int color) {
		for (int y = y0; y < y1; y++)
			for (int x = x0; x < x1; x++)
				if (renderer.pixel(x, y) != color) return false;
		return true;
	}

	private static boolean hasColor(TestRenderer renderer, int x0, int y0, int x1, int y1, int color) {
		for (int y = y0; y < y1; y++)
			for (int x = x0; x < x1; x++)
				if (renderer.pixel(x, y) == color) return true;
		return false;
	}
}

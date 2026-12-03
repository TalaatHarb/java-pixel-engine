package net.talaatharb.gameengine.sandbox;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Input;
import net.talaatharb.gameengine.input.Keyboard;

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
		@Override public void release() { keyboard.release(); }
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
		TestRenderer renderer = new TestRenderer(200, 304);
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
}

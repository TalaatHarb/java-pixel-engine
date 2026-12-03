package net.talaatharb.gameengine.input;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class KeyboardTests {
	private static class TestKeyboard extends Keyboard {
		void key(int code, boolean down) { setKeyDown(code, down); }
		@Override public void release() { clearKeys(); }
	}

	@Test
	void transitionsAreConsumedOnceAndSurviveQuickRelease() {
		TestKeyboard keyboard = new TestKeyboard();
		keyboard.key(Keyboard.VK_SPACE, true);
		keyboard.key(Keyboard.VK_SPACE, true);
		keyboard.key(Keyboard.VK_SPACE, false);
		assertFalse(keyboard.isKeyPressed(Keyboard.VK_SPACE));
		assertTrue(keyboard.consumeKeyPress(Keyboard.VK_SPACE));
		assertFalse(keyboard.consumeKeyPress(Keyboard.VK_SPACE));
		keyboard.key(Keyboard.VK_SPACE, true);
		assertTrue(keyboard.consumeKeyPress(Keyboard.VK_SPACE));
		keyboard.release();
		assertFalse(keyboard.isKeyPressed(Keyboard.VK_SPACE));
		assertFalse(keyboard.consumeKeyPress(Keyboard.VK_SPACE));
	}
}

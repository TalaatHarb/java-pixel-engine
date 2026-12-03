package net.talaatharb.gameengine.graphics;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TextRenderingTests {
	private static class TestRenderer extends Renderer {
		TestRenderer(int width, int height) {
			super(width, height);
			pixels = new int[width * height];
		}
		int pixel(int x, int y) { return pixels[y * width + x]; }
	}

	@Test
	void rendersScaledTextWithTransparentBackgroundAndNewlines() {
		TestRenderer renderer = new TestRenderer(30, 30);
		renderer.fillRec(0, 0, 30, 30, 7);
		renderer.text("a\nA", 0, 0, 42, 2);
		assertEquals(7, renderer.pixel(0, 0));
		assertEquals(42, renderer.pixel(2, 0));
		assertEquals(42, renderer.pixel(3, 1));
		assertEquals(42, renderer.pixel(2, 16));
		assertEquals(7, renderer.pixel(2, 14));
	}

	@Test
	void clipsTextAndUsesOneFallbackGlyphPerUnsupportedCodePoint() {
		TestRenderer clipped = new TestRenderer(3, 7);
		clipped.text("A", -1, 0, 9);
		assertEquals(9, clipped.pixel(0, 0));
		assertEquals(0, clipped.pixel(0, 1));

		TestRenderer fallback = new TestRenderer(12, 7);
		TestRenderer question = new TestRenderer(12, 7);
		fallback.text("\uD83D\uDE00", 0, 0, 9);
		question.text("?", 0, 0, 9);
		assertArrayEquals(question.pixels, fallback.pixels);
		assertThrows(IllegalArgumentException.class, () -> fallback.text("x", 0, 0, 1, 0));
	}

	@Test
	void measuresWidestLineForAlignment() {
		assertEquals(0, Renderer.textWidth(""));
		assertEquals(5, Renderer.textWidth("A"));
		assertEquals(23, Renderer.textWidth("AB\nABCD"));
		assertEquals(46, Renderer.textWidth("ABCD\nA", 2));
		TestRenderer renderer = new TestRenderer(21, 7);
		renderer.textCentered("A", 10, 0, 5, 1);
		// 'A' occupies x 8..12; its top row lights x 9..11, symmetric around x 10.
		assertEquals(0, renderer.pixel(8, 0));
		assertEquals(5, renderer.pixel(9, 0));
		assertEquals(5, renderer.pixel(11, 0));
		assertEquals(0, renderer.pixel(12, 0));
	}

	@Test
	void rendersEveryPrintableAsciiCharacter() {
		TestRenderer question = new TestRenderer(6, 7);
		question.text("?", 0, 0, 1);
		for (char c = 32; c <= 126; c++) {
			if (c == '?') continue;
			TestRenderer renderer = new TestRenderer(6, 7);
			renderer.text(Character.toString(c), 0, 0, 1);
			assertFalse(java.util.Arrays.equals(question.pixels, renderer.pixels), "Missing glyph: " + c);
		}
	}
}

package net.talaatharb.gameengine.graphics;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class Renderer {

	protected int height;

	protected int[] pixels;

	protected int width;

	public Renderer(final int width, final int height) {
		this.width = width;
		this.height = height;

		log.debug("Constructing renderer");
	}

	public void clear() {
		for (int y = 0; y < height; y++) {
			final int yShift = y * width;
			for (int x = 0; x < width; x++) {
				pixels[x + yShift] = 0x000000;
			}
		}
	}

	public void fillRec(final int x, final int y, final int w, final int h,
			final int fillColor) {
		final int lastY = y + h;
		final int lastX = x + w;
		for (int j = y; j < lastY; j++) {

			if (j >= this.height || j < 0)
				continue;

			final int yShift = j * this.width;
			for (int i = x; i < lastX; i++) {
				if (i >= this.width || i < 0)
					continue;

				pixels[i + yShift] = fillColor;
			}

		}
	}

	public void fillCircle(final int centerX, final int centerY, final int radius,
			final int fillColor) {
		if (radius < 0) throw new IllegalArgumentException("radius must be non-negative");
		for (int y = -radius; y <= radius; y++) {
			int halfWidth = (int) Math.sqrt((long) radius * radius - (long) y * y);
			fillRec(centerX - halfWidth, centerY + y, halfWidth * 2 + 1, 1, fillColor);
		}
	}

	/**
	 * Draws a transparent 5x7 pixel font. Lowercase uses uppercase glyphs and
	 * printable ASCII is supported and other characters render as '?'.
	 * Newlines start a new 8-pixel line.
	 */
	public void text(String text, int x, int y, int color, int scale) {
		java.util.Objects.requireNonNull(text, "text");
		if (scale <= 0) throw new IllegalArgumentException("scale must be positive");
		int cursorX = x;
		int cursorY = y;
		for (int offset = 0; offset < text.length();) {
			int codePoint = text.codePointAt(offset);
			offset += Character.charCount(codePoint);
			if (codePoint == '\n') {
				cursorX = x;
				cursorY += 8 * scale;
				continue;
			}
			if (codePoint == '\r') continue;
			String[] glyph = PixelFont.glyph(codePoint);
			for (int row = 0; row < 7; row++) {
				for (int col = 0; col < 5; col++) {
					if (glyph[row].charAt(col) == '1')
						fillRec(cursorX + col * scale, cursorY + row * scale, scale, scale, color);
				}
			}
			cursorX += 6 * scale;
		}
	}

	public void text(String text, int x, int y, int color) {
		text(text, x, y, color, 1);
	}

	/** Width in pixels of the widest line drawn by {@link #text}, excluding trailing spacing. */
	public static int textWidth(String text, int scale) {
		java.util.Objects.requireNonNull(text, "text");
		if (scale <= 0) throw new IllegalArgumentException("scale must be positive");
		int widest = 0;
		int current = 0;
		for (int offset = 0; offset < text.length();) {
			int codePoint = text.codePointAt(offset);
			offset += Character.charCount(codePoint);
			if (codePoint == '\n') {
				widest = Math.max(widest, current);
				current = 0;
			} else if (codePoint != '\r') {
				current++;
			}
		}
		widest = Math.max(widest, current);
		return widest == 0 ? 0 : (widest * 6 - 1) * scale;
	}

	public static int textWidth(String text) {
		return textWidth(text, 1);
	}

	/** Draws text horizontally centered on centerX; multi-line text is left-aligned within the block. */
	public void textCentered(String text, int centerX, int y, int color, int scale) {
		text(text, centerX - textWidth(text, scale) / 2, y, color, scale);
	}

	/** Draws a sprite with its top-left corner at x, y. */
	public void sprite(final Sprite sprite, final int x, final int y) {
		sprite(sprite, x, y, 1, false, false);
	}

	public void sprite(final Sprite sprite, final int x, final int y, final boolean flipX,
			final boolean flipY) {
		sprite(sprite, x, y, 1, flipX, flipY);
	}

	/**
	 * Draws a sprite scaled by a whole factor, optionally mirrored. Transparent
	 * pixels (alpha 0) are skipped and translucent pixels are blended.
	 */
	public void sprite(final Sprite sprite, final int x, final int y, final int scale,
			final boolean flipX, final boolean flipY) {
		if (scale <= 0) throw new IllegalArgumentException("scale must be positive");
		final int w = sprite.getWidth();
		final int h = sprite.getHeight();
		final int[] spritePixels = sprite.getPixels();
		final int startY = Math.max(0, y), endY = Math.min(this.height, y + h * scale);
		final int startX = Math.max(0, x), endX = Math.min(this.width, x + w * scale);
		for (int targetY = startY; targetY < endY; targetY++) {
			int sourceY = (targetY - y) / scale;
			if (flipY) sourceY = h - 1 - sourceY;
			final int sourceShift = sourceY * w;
			final int targetShift = targetY * this.width;
			for (int targetX = startX; targetX < endX; targetX++) {
				int sourceX = (targetX - x) / scale;
				if (flipX) sourceX = w - 1 - sourceX;
				final int argb = spritePixels[sourceX + sourceShift];
				final int alpha = argb >>> 24;
				if (alpha == 0) continue;
				final int index = targetX + targetShift;
				pixels[index] = alpha == 0xff ? argb & 0xffffff : blend(pixels[index], argb, alpha);
			}
		}
	}

	private static int blend(final int background, final int argb, final int alpha) {
		final int inverse = 0xff - alpha;
		final int r = (((argb >> 16) & 0xff) * alpha + ((background >> 16) & 0xff) * inverse) / 0xff;
		final int g = (((argb >> 8) & 0xff) * alpha + ((background >> 8) & 0xff) * inverse) / 0xff;
		final int b = ((argb & 0xff) * alpha + (background & 0xff) * inverse) / 0xff;
		return (r << 16) | (g << 8) | b;
	}

}

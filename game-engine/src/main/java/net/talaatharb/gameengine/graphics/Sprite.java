package net.talaatharb.gameengine.graphics;

import lombok.Getter;

/**
 * An immutable ARGB image. Pixels with alpha 0 are transparent, alpha 255 is
 * opaque and values in between are blended when rendered.
 */
@Getter
public class Sprite {

	private final int height;
	private final int[] pixels;
	private final int width;

	/** A sprite spanning cellsX x cellsY cells of a sheet, starting at cell (indexX, indexY). */
	public Sprite(final SpriteSheet spriteSheet, final int indexX,
			final int indexY, final int cellsX, final int cellsY) {
		if (indexX < 0 || indexY < 0 || cellsX <= 0 || cellsY <= 0
				|| (indexX + cellsX) > spriteSheet.getCellsX()
				|| (indexY + cellsY) > spriteSheet.getCellsY()) {
			throw new IndexOutOfBoundsException(String.format(
					"Cells %d,%d size %dx%d outside sprite sheet: %s",
					indexX, indexY, cellsX, cellsY, spriteSheet.getPath()));
		}
		final Sprite region = spriteSheet.region(indexX * spriteSheet.getCellWidth(),
				indexY * spriteSheet.getCellHeight(), cellsX * spriteSheet.getCellWidth(),
				cellsY * spriteSheet.getCellHeight());
		this.width = region.width;
		this.height = region.height;
		this.pixels = region.pixels;
	}

	/** A sprite from ARGB pixels in row-major order; the array is copied. */
	public Sprite(final int width, final int height, final int[] pixels) {
		this(width, height, pixels.clone(), true);
	}

	private Sprite(final int width, final int height, final int[] pixels, final boolean validate) {
		if (width <= 0 || height <= 0 || pixels.length != width * height) {
			throw new IllegalArgumentException("Pixels do not match sprite size " + width + "x" + height);
		}
		this.width = width;
		this.height = height;
		this.pixels = pixels;
	}

	static Sprite wrap(final int width, final int height, final int[] pixels) {
		return new Sprite(width, height, pixels, true);
	}

	/** The ARGB pixel at x, y. */
	public int pixel(final int x, final int y) {
		return pixels[y * width + x];
	}

	/**
	 * A copy where pixels of the given RGB color become transparent, for
	 * images that use a key color such as magenta instead of alpha.
	 */
	public Sprite withColorKey(final int rgb) {
		final int[] keyed = pixels.clone();
		for (int i = 0; i < keyed.length; i++) {
			if ((keyed[i] & 0xffffff) == (rgb & 0xffffff)) {
				keyed[i] = 0;
			}
		}
		return new Sprite(width, height, keyed, true);
	}
}

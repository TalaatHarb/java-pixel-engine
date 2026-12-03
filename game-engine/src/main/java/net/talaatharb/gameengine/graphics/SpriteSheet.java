package net.talaatharb.gameengine.graphics;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/**
 * An image divided into a grid of equally sized cells. Pixels are ARGB; cells
 * are addressed by column and row, or by a row-major index.
 */
@Getter
@Setter(value = AccessLevel.PACKAGE)
public class SpriteSheet {

	public static final boolean DEFAULT_EXTERNAL = false;
	public static final int DEFAULT_SIZE = 16;

	private final int cellWidth;
	private final int cellHeight;
	private int cellsX;
	private int cellsY;
	private final boolean external;

	private int height;
	private final String path;
	private int[] pixels;
	private int width;

	/** Loads a sheet with cellWidth x cellHeight cells from a resource or file path. */
	public SpriteSheet(final String path, final int cellWidth, final int cellHeight,
			final boolean external, final SpriteSheetLoader loader) throws IOException {
		this.path = path;
		this.cellWidth = requirePositive(cellWidth, "cellWidth");
		this.cellHeight = requirePositive(cellHeight, "cellHeight");
		this.external = external;
		loader.load(this);
		initialize();
	}

	public SpriteSheet(final String path, final int size, final boolean external,
			final SpriteSheetLoader loader) throws IOException {
		this(path, size, size, external, loader);
	}

	public SpriteSheet(final String path, final SpriteSheetLoader loader) throws IOException {
		this(path, DEFAULT_SIZE, DEFAULT_EXTERNAL, loader);
	}

	/** A sheet backed by in-memory ARGB pixels, for example generated at runtime. */
	public SpriteSheet(final int width, final int height, final int[] pixels,
			final int cellWidth, final int cellHeight) {
		this.path = null;
		this.external = false;
		this.cellWidth = requirePositive(cellWidth, "cellWidth");
		this.cellHeight = requirePositive(cellHeight, "cellHeight");
		this.width = width;
		this.height = height;
		this.pixels = pixels == null ? null : pixels.clone();
		initialize();
	}

	private void initialize() {
		if (pixels == null || width <= 0 || height <= 0 || pixels.length != width * height) {
			throw new IllegalStateException("Sprite sheet has no valid pixel data: " + path);
		}
		cellsX = width / cellWidth;
		cellsY = height / cellHeight;
	}

	/** Square cell size; the cell width for sheets with rectangular cells. */
	public int getSize() {
		return cellWidth;
	}

	public int cellCount() {
		return cellsX * cellsY;
	}

	public Sprite sprite(final int column, final int row) {
		return new Sprite(this, column, row, 1, 1);
	}

	/** A sprite spanning columns x rows cells, starting at the given cell. */
	public Sprite sprite(final int column, final int row, final int columns, final int rows) {
		return new Sprite(this, column, row, columns, rows);
	}

	/** The cell at a row-major index (left to right, then top to bottom). */
	public Sprite sprite(final int index) {
		if (index < 0 || index >= cellCount()) {
			throw new IndexOutOfBoundsException("Cell " + index + " outside sprite sheet: " + path);
		}
		return sprite(index % cellsX, index / cellsX);
	}

	/** count consecutive cells starting at a row-major index, e.g. animation frames. */
	public List<Sprite> sprites(final int firstIndex, final int count) {
		final List<Sprite> result = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			result.add(sprite(firstIndex + i));
		}
		return result;
	}

	/** Every cell of one row. */
	public List<Sprite> row(final int row) {
		return sprites(row * cellsX, cellsX);
	}

	/** A sprite from an arbitrary pixel rectangle, for sheets that are not a uniform grid. */
	public Sprite region(final int x, final int y, final int regionWidth, final int regionHeight) {
		if (regionWidth <= 0 || regionHeight <= 0 || x < 0 || y < 0
				|| x + regionWidth > width || y + regionHeight > height) {
			throw new IndexOutOfBoundsException(String.format(
					"Region %d,%d %dx%d outside sprite sheet %dx%d: %s",
					x, y, regionWidth, regionHeight, width, height, path));
		}
		final int[] region = new int[regionWidth * regionHeight];
		for (int row = 0; row < regionHeight; row++) {
			System.arraycopy(pixels, (y + row) * width + x, region, row * regionWidth, regionWidth);
		}
		return Sprite.wrap(regionWidth, regionHeight, region);
	}

	private static int requirePositive(final int value, final String name) {
		if (value <= 0) {
			throw new IllegalArgumentException(name + " must be positive");
		}
		return value;
	}
}

package net.talaatharb.gameengine.graphics;

import java.util.Map;

/** Builds in-memory images for tests, keyed by path. */
public final class TestImages {
	private TestImages() {
	}

	/** A loader that serves the given ARGB images; unknown paths fail. */
	public static SpriteSheetLoader loader(Map<String, int[][]> images) {
		return sheet -> {
			int[][] rows = images.get(sheet.getPath());
			if (rows == null) {
				throw new java.io.IOException("Missing " + sheet.getPath());
			}
			int h = rows.length, w = rows[0].length;
			int[] pixels = new int[w * h];
			for (int y = 0; y < h; y++) {
				System.arraycopy(rows[y], 0, pixels, y * w, w);
			}
			sheet.setWidth(w);
			sheet.setHeight(h);
			sheet.setPixels(pixels);
		};
	}

	/** An image of horizontally adjacent square cells, each filled with one color. */
	public static int[][] strip(int cell, int... argb) {
		int[][] rows = new int[cell][cell * argb.length];
		for (int y = 0; y < cell; y++) {
			for (int x = 0; x < cell * argb.length; x++) {
				rows[y][x] = argb[x / cell];
			}
		}
		return rows;
	}
}

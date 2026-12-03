package net.talaatharb.gameengine.graphics;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import lombok.extern.slf4j.Slf4j;

/**
 * Loads and caches images referenced by path, such as project-relative paths
 * in scene files. A failed load is logged once and returns null until
 * {@link #clear()} is called.
 */
@Slf4j
public class AssetManager {

	private final SpriteSheetLoader loader;
	private final boolean external;
	private final UnaryOperator<String> resolver;
	private final Map<String, SpriteSheet> images = new HashMap<>();
	private final Map<String, SpriteSheet> sheets = new HashMap<>();
	private final Set<String> failed = new HashSet<>();

	/**
	 * @param loader   reads image files or resources
	 * @param external true to load files, false to load classpath resources
	 * @param resolver maps a scene path to the file or resource path to load
	 */
	public AssetManager(SpriteSheetLoader loader, boolean external, UnaryOperator<String> resolver) {
		this.loader = java.util.Objects.requireNonNull(loader, "loader");
		this.external = external;
		this.resolver = resolver == null ? UnaryOperator.identity() : resolver;
	}

	/** Loads classpath resources by their scene path, as in packaged games. */
	public static AssetManager resources(SpriteSheetLoader loader) {
		return new AssetManager(loader, false, UnaryOperator.identity());
	}

	/** The whole image as a sheet with 1x1 cells, or null if it cannot be loaded. */
	public synchronized SpriteSheet image(String path) {
		if (path == null || path.isBlank()) {
			return null;
		}
		SpriteSheet image = images.get(path);
		if (image == null && !failed.contains(path)) {
			try {
				image = new SpriteSheet(resolver.apply(path), 1, 1, external, loader);
				images.put(path, image);
			} catch (IOException | RuntimeException e) {
				failed.add(path);
				log.warn("Could not load image {}: {}", path, e.getMessage());
			}
		}
		return image;
	}

	/** The image split into cellWidth x cellHeight cells, or null if it cannot be loaded. */
	public synchronized SpriteSheet sheet(String path, int cellWidth, int cellHeight) {
		SpriteSheet image = image(path);
		if (image == null || cellWidth <= 0 || cellHeight <= 0) {
			return null;
		}
		return sheets.computeIfAbsent(path + "|" + cellWidth + "x" + cellHeight,
				key -> new SpriteSheet(image.getWidth(), image.getHeight(), image.getPixels(), cellWidth,
						cellHeight));
	}

	/** Forgets cached images and failures so changed files are loaded again. */
	public synchronized void clear() {
		images.clear();
		sheets.clear();
		failed.clear();
	}
}

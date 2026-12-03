package net.talaatharb.gameengine.scripting;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import net.talaatharb.gameengine.scene.Entity;

/**
 * Loads prefab templates ({@code *.prefab.json}) by relative path for
 * {@link net.talaatharb.gameengine.scene.Scene#instantiate}. Templates are
 * parsed once and cached; the scene copies them for every instance.
 */
public final class PrefabLoader implements Function<String, Entity> {

	private final Function<String, String> reader;
	private final Map<String, Entity> cache = new ConcurrentHashMap<>();

	private PrefabLoader(Function<String, String> reader) {
		this.reader = reader;
	}

	/** Prefabs read from files relative to a project directory. */
	public static PrefabLoader fromDirectory(Path root) {
		return new PrefabLoader(path -> {
			try {
				return Files.readString(root.resolve(path), StandardCharsets.UTF_8);
			} catch (IOException e) {
				throw new UncheckedIOException("Unable to read prefab " + path, e);
			}
		});
	}

	/** Prefabs read from classpath resources, as in built games. */
	public static PrefabLoader fromResources() {
		return new PrefabLoader(path -> {
			ClassLoader loader = Thread.currentThread().getContextClassLoader();
			try (InputStream in = (loader != null ? loader : PrefabLoader.class.getClassLoader())
					.getResourceAsStream(path)) {
				if (in == null) {
					throw new IllegalArgumentException("Prefab not found: " + path);
				}
				return new String(in.readAllBytes(), StandardCharsets.UTF_8);
			} catch (IOException e) {
				throw new UncheckedIOException("Unable to read prefab " + path, e);
			}
		});
	}

	@Override
	public Entity apply(String path) {
		return cache.computeIfAbsent(path, p -> SceneIO.prefabFromJson(reader.apply(p)));
	}
}

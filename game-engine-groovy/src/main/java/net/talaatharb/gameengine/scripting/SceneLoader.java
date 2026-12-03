package net.talaatharb.gameengine.scripting;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

import net.talaatharb.gameengine.scene.Scene;

/**
 * Loads scene files ({@code *.scene.json}) by relative path for
 * {@link Scene#load(String)}. Every call reads the file again, so scenes edited
 * while playing are picked up; the loaded scene remembers its
 * {@link Scene#getPath() path} for {@link Scene#reload()}.
 */
public final class SceneLoader implements Function<String, Scene> {

	private final Function<String, String> reader;

	private SceneLoader(Function<String, String> reader) {
		this.reader = reader;
	}

	/** Scenes read from files relative to a project directory. */
	public static SceneLoader fromDirectory(Path root) {
		return new SceneLoader(path -> {
			try {
				return Files.readString(root.resolve(path), StandardCharsets.UTF_8);
			} catch (IOException e) {
				throw new UncheckedIOException("Unable to read scene " + path, e);
			}
		});
	}

	/** Scenes read from classpath resources, as in built games. */
	public static SceneLoader fromResources() {
		return new SceneLoader(path -> {
			ClassLoader loader = Thread.currentThread().getContextClassLoader();
			try (InputStream in = (loader != null ? loader : SceneLoader.class.getClassLoader())
					.getResourceAsStream(path)) {
				if (in == null) {
					throw new IllegalArgumentException("Scene not found: " + path);
				}
				return new String(in.readAllBytes(), StandardCharsets.UTF_8);
			} catch (IOException e) {
				throw new UncheckedIOException("Unable to read scene " + path, e);
			}
		});
	}

	@Override
	public Scene apply(String path) {
		Scene scene = SceneIO.fromJson(reader.apply(path));
		scene.setPath(path);
		return scene;
	}
}

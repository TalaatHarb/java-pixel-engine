package net.talaatharb.gameengine.editor;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;

import lombok.Getter;
import lombok.Setter;

/** Release settings stored in the project's {@code project.properties}. */
@Getter
@Setter
public class BuildSettings {
	public static final String FILE = "project.properties";

	private static final Pattern VERSION = Pattern.compile("\\d+(\\.\\d+){0,2}");

	private String title;
	private String version = "1.0.0";
	/** Project-relative path of the scene the game starts with. */
	private String mainScene;
	private int scale = 3;

	public static BuildSettings load(Project project) throws IOException {
		BuildSettings settings = new BuildSettings();
		Properties properties = new Properties();
		Path file = project.getRoot().resolve(FILE);
		if (Files.isRegularFile(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				properties.load(reader);
			}
		}
		settings.title = properties.getProperty("title", project.getName());
		settings.version = properties.getProperty("version", settings.version);
		settings.mainScene = properties.getProperty("mainScene");
		if (settings.mainScene == null) {
			List<Path> scenes = project.scenes();
			settings.mainScene = scenes.isEmpty() ? "scenes/main" + Project.SCENE_SUFFIX
					: project.relativize(scenes.get(0));
		}
		try {
			settings.scale = Integer.parseInt(properties.getProperty("scale", "3").trim());
		} catch (NumberFormatException e) {
			settings.scale = 3;
		}
		return settings;
	}

	public void save(Project project) throws IOException {
		Properties properties = new Properties();
		properties.setProperty("title", title);
		properties.setProperty("version", version);
		properties.setProperty("mainScene", mainScene);
		properties.setProperty("scale", Integer.toString(scale));
		try (Writer writer = Files.newBufferedWriter(project.getRoot().resolve(FILE), StandardCharsets.UTF_8)) {
			properties.store(writer, "Pixel Editor project settings");
		}
	}

	/** The executable name: the title without characters that are unsafe in file names. */
	public String appName() {
		return title == null ? "" : title.replaceAll("[^A-Za-z0-9 _-]", "").trim();
	}

	/** A Maven artifact id derived from the app name. */
	public String artifactId() {
		String id = appName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
				.replaceAll("^-+|-+$", "");
		return id.isEmpty() ? "game" : id;
	}

	public void validate(Project project) throws IOException {
		if (appName().isEmpty()) {
			throw new IOException("The game title needs at least one letter or digit.");
		}
		if (version == null || !VERSION.matcher(version).matches()) {
			throw new IOException("Use a numeric version such as 1.0.0 (up to three numbers).");
		}
		if (scale < 1 || scale > 16) {
			throw new IOException("The window scale must be between 1 and 16.");
		}
		if (mainScene == null || !Files.isRegularFile(project.resolve(mainScene))
				|| !project.resolve(mainScene).startsWith(project.getScenesDir())) {
			throw new IOException("Main scene not found in scenes/: " + mainScene);
		}
	}
}

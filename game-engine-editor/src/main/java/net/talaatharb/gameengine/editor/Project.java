package net.talaatharb.gameengine.editor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.Getter;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;
import net.talaatharb.gameengine.scripting.SceneIO;

/**
 * A project folder holding {@code scenes/*.scene.json}, {@code scripts/*.groovy}
 * and {@code prefabs/*.prefab.json}.
 */
public class Project {
	public static final String SCENE_SUFFIX = ".scene.json";
	public static final String PREFAB_SUFFIX = ".prefab.json";
	public static final String SCRIPT_SUFFIX = ".groovy";

	private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

	static final String SCRIPT_TEMPLATE = String.join("\n",
			"// Entity script. 'entity' is the owning entity and 'scene' the running scene.",
			"// 'input', 'keyboard', 'mouse', 'width' and 'height' are available too.",
			"",
			"void start() {",
			"}",
			"",
			"void update(dt) {",
			"}",
			"");

	@Getter
	private final Path root;

	public Project(Path root) throws IOException {
		this.root = root.toAbsolutePath().normalize();
		Files.createDirectories(getScenesDir());
		Files.createDirectories(getScriptsDir());
	}

	public Path getScenesDir() {
		return root.resolve("scenes");
	}

	public Path getScriptsDir() {
		return root.resolve("scripts");
	}

	public Path getPrefabsDir() {
		return root.resolve("prefabs");
	}

	public String getName() {
		return root.getFileName() == null ? root.toString() : root.getFileName().toString();
	}

	/** Project-relative path with forward slashes, as stored in scene files. */
	public String relativize(Path file) {
		return root.relativize(file.toAbsolutePath().normalize()).toString().replace('\\', '/');
	}

	public Path resolve(String relative) {
		return root.resolve(relative).normalize();
	}

	public List<Path> scenes() throws IOException {
		return list(getScenesDir(), SCENE_SUFFIX);
	}

	public List<String> scripts() throws IOException {
		return list(getScriptsDir(), SCRIPT_SUFFIX).stream().map(this::relativize)
				.collect(Collectors.toList());
	}

	/** Prefab files as project-relative paths, as used by {@code scene.instantiate(...)}. */
	public List<String> prefabs() throws IOException {
		if (!Files.isDirectory(getPrefabsDir())) {
			return List.of();
		}
		return list(getPrefabsDir(), PREFAB_SUFFIX).stream().map(this::relativize).collect(Collectors.toList());
	}

	public static boolean isPrefab(Path file) {
		return file.getFileName().toString().endsWith(PREFAB_SUFFIX);
	}

	/** The prefab file for a name, e.g. {@code prefabs/bullet.prefab.json}; the name is validated. */
	public Path prefabFile(String name) throws IOException {
		return getPrefabsDir().resolve(checkName(name) + PREFAB_SUFFIX);
	}

	/** Saves a copy of an entity (with its components and children) as a prefab, replacing any existing one. */
	public Path savePrefab(String name, Entity entity) throws IOException {
		Path file = prefabFile(name);
		Files.createDirectories(file.getParent());
		SceneIO.savePrefab(entity, file);
		return file;
	}

	/** Image files anywhere in the project except hidden folders and build output, as relative paths. */
	public List<String> images() throws IOException {
		try (Stream<Path> files = Files.walk(root)) {
			return files.filter(Files::isRegularFile).filter(Project::isImage)
					.map(this::relativize)
					.filter(rel -> !rel.startsWith("build/")
							&& java.util.Arrays.stream(rel.split("/")).noneMatch(p -> p.startsWith(".")))
					.sorted().collect(Collectors.toList());
		}
	}

	public static boolean isImage(Path file) {
		String name = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
		return name.endsWith(".png") || name.endsWith(".gif") || name.endsWith(".bmp")
				|| name.endsWith(".jpg") || name.endsWith(".jpeg");
	}

	private static List<Path> list(Path dir, String suffix) throws IOException {
		try (Stream<Path> files = Files.list(dir)) {
			return files.filter(f -> f.getFileName().toString().endsWith(suffix)).sorted()
					.collect(Collectors.toList());
		}
	}

	public Path createScript(String name) throws IOException {
		Path file = getScriptsDir().resolve(checkName(name) + SCRIPT_SUFFIX);
		Files.writeString(file, SCRIPT_TEMPLATE, StandardCharsets.UTF_8);
		return file;
	}

	public Path createScene(String name) throws IOException {
		Path file = getScenesDir().resolve(checkName(name) + SCENE_SUFFIX);
		Scene scene = new Scene();
		scene.setName(name);
		Entity label = new Entity("Title", Shape.TEXT);
		label.setText(name.toUpperCase());
		label.setX(8);
		label.setY(8);
		scene.add(label);
		SceneIO.save(scene, file);
		return file;
	}

	/** True when the folder already looks like a project. */
	public static boolean isProject(Path dir) {
		return Files.isDirectory(dir.resolve("scenes")) || Files.isRegularFile(dir.resolve(BuildSettings.FILE));
	}

	/**
	 * Creates a project in an empty or new folder with a starter scene: a title
	 * and a player moved by {@code scripts/player.groovy}.
	 */
	public static Project create(Path dir) throws IOException {
		if (isProject(dir)) {
			throw new IOException("A project already exists in " + dir);
		}
		Project project = new Project(dir);
		Path script = project.getScriptsDir().resolve("player" + SCRIPT_SUFFIX);
		Files.writeString(script, PLAYER_TEMPLATE, StandardCharsets.UTF_8);
		Path sceneFile = project.createScene("main");
		Scene scene = SceneIO.load(sceneFile);
		scene.find("Title").setText(project.getName().toUpperCase() + "\nARROWS MOVE  ESC QUITS");
		Entity player = new Entity("Player", Shape.RECTANGLE);
		player.setX(150);
		player.setY(90);
		player.setColor(0x4fc3f7);
		player.setScript(project.relativize(script));
		scene.add(player);
		SceneIO.save(scene, sceneFile);
		BuildSettings.load(project).save(project);
		return project;
	}

	static final String PLAYER_TEMPLATE = String.join("\n",
			"// Moves the player with the arrow keys; Escape stops the game.",
			"speed = 90",
			"",
			"void update(dt) {",
			"    if (keyboard.isKeyPressed(VK_LEFT)) entity.x -= speed * dt",
			"    if (keyboard.isKeyPressed(VK_RIGHT)) entity.x += speed * dt",
			"    if (keyboard.isKeyPressed(VK_UP)) entity.y -= speed * dt",
			"    if (keyboard.isKeyPressed(VK_DOWN)) entity.y += speed * dt",
			"    if (keyboard.consumeKeyPress(VK_ESCAPE)) game.stop()",
			"}",
			"");

	/** The first scene in the project, creating {@code main} if there is none. */
	public Path defaultScene() throws IOException {
		List<Path> scenes = scenes();
		return scenes.isEmpty() ? createScene("main") : scenes.get(0);
	}

	private static String checkName(String name) throws IOException {
		if (name == null || !NAME.matcher(name).matches()) {
			throw new IOException("Use letters, digits and underscores only: " + name);
		}
		return name;
	}

	public static String displayName(Path file) {
		String name = file.getFileName().toString();
		if (name.endsWith(SCENE_SUFFIX)) {
			return name.substring(0, name.length() - SCENE_SUFFIX.length());
		}
		return name.endsWith(PREFAB_SUFFIX) ? name.substring(0, name.length() - PREFAB_SUFFIX.length()) + " (prefab)"
				: name;
	}
}

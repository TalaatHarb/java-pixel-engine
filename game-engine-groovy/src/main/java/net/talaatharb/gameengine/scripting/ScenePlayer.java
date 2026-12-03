package net.talaatharb.gameengine.scripting;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import lombok.Getter;
import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.components.ScriptComponent;

/**
 * Plays a copy of a scene, attaching each entity's script as a behaviour and
 * loading the scripts of {@link ScriptComponent}s, which can also read
 * {@code component}. Entities spawned while playing (for example with
 * {@code scene.instantiate('prefabs/bullet.prefab.json', x, y)}) get their
 * scripts the same way. When a script calls
 * {@code scene.load('scenes/level2.scene.json')} or {@code scene.reload()}, the
 * player replaces the scene with a fresh copy after the frame, carrying over
 * {@code scene.state} and the asset manager.
 */
public class ScenePlayer {

	@Getter
	private Scene scene;

	private final Game game;

	private final Function<String, GameScript> scriptLoader;

	private final Function<String, Entity> prefabLoader;

	private final Function<String, Scene> sceneLoader;

	private final List<ScriptBehaviour> behaviours = new ArrayList<>();

	public ScenePlayer(Scene source, Game game, Function<String, GameScript> scriptLoader) {
		this(source, game, scriptLoader, null);
	}

	/**
	 * @param prefabLoader loads prefab templates by path for the played scene, or
	 *                     null to keep the source scene's loader
	 */
	public ScenePlayer(Scene source, Game game, Function<String, GameScript> scriptLoader,
			Function<String, Entity> prefabLoader) {
		this(source, game, scriptLoader, prefabLoader, null);
	}

	/**
	 * @param prefabLoader loads prefab templates by path, or null to keep the source scene's loader
	 * @param sceneLoader  loads scene files by path for {@link Scene#load(String)}, or null when
	 *                     the game has a single scene
	 */
	public ScenePlayer(Scene source, Game game, Function<String, GameScript> scriptLoader,
			Function<String, Entity> prefabLoader, Function<String, Scene> sceneLoader) {
		this.game = game;
		this.scriptLoader = scriptLoader;
		this.prefabLoader = prefabLoader;
		this.sceneLoader = sceneLoader;
		scene = prepare(source);
	}

	private Scene prepare(Scene source) {
		Scene played = source.copy();
		if (prefabLoader != null) {
			played.setPrefabs(prefabLoader);
		}
		behaviours.clear();
		for (Entity entity : played.all()) {
			attachScripts(entity, played);
		}
		played.addSpawnListener(spawned -> {
			attachScripts(spawned, played);
			spawned.descendants().forEach(child -> attachScripts(child, played));
		});
		return played;
	}

	private void attachScripts(Entity entity, Scene owner) {
		String script = entity.getScript();
		if (script != null && !script.isBlank()) {
			ScriptBehaviour behaviour = new ScriptBehaviour(scriptLoader.apply(script), entity, owner, game);
			entity.addBehaviour(behaviour);
			behaviours.add(behaviour);
		}
		for (ScriptComponent component : entity.getComponents(ScriptComponent.class)) {
			if (!component.getPath().isBlank()) {
				GameScript loaded = scriptLoader.apply(component.getPath());
				ScriptBehaviour behaviour = new ScriptBehaviour(loaded, entity, owner, game);
				loaded.set("component", component);
				component.setRuntime(behaviour);
				behaviours.add(behaviour);
			}
		}
	}

	/**
	 * Replaces the playing scene with a fresh copy of a scene file and starts it.
	 * The previous scene's {@code state}, assets and prefab loader carry over.
	 */
	public void loadScene(String path) {
		if (sceneLoader == null) {
			throw new IllegalStateException("Cannot load " + path + ": this player has no scene loader");
		}
		Scene loaded = sceneLoader.apply(path);
		if (loaded.getPath() == null) {
			loaded.setPath(path);
		}
		Scene previous = scene;
		if (loaded.getAssets() == null) {
			loaded.setAssets(previous.getAssets());
		}
		if (loaded.getPrefabs() == null) {
			loaded.setPrefabs(previous.getPrefabs());
		}
		scene = prepare(loaded);
		scene.getState().putAll(previous.getState());
		scene.start();
	}

	/** Loads script paths relative to a project directory, with hot reload. */
	public static Function<String, GameScript> projectScripts(Path projectDir) {
		return script -> GameScript.fromFile(projectDir.resolve(script));
	}

	/** Loads prefab paths relative to a project directory. */
	public static Function<String, Entity> projectPrefabs(Path projectDir) {
		return PrefabLoader.fromDirectory(projectDir);
	}

	/** Loads scene paths relative to a project directory. */
	public static Function<String, Scene> projectScenes(Path projectDir) {
		return SceneLoader.fromDirectory(projectDir);
	}

	/** Scripts of entities currently in the scene. */
	public List<ScriptBehaviour> getBehaviours() {
		return Collections.unmodifiableList(behaviours);
	}

	public void start() {
		scene.start();
	}

	/** Updates the scene, then switches scenes if a script asked to. */
	public void update(long delta) {
		scene.update(delta);
		behaviours.removeIf(behaviour -> behaviour.getEntity().isDestroyed());
		String requested = scene.takeRequestedScene();
		if (requested != null) {
			loadScene(requested);
		}
	}

	public void render(Renderer renderer) {
		scene.render(renderer);
	}
}

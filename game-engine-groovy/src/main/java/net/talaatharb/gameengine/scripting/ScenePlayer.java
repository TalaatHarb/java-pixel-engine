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
 * {@code component}.
 */
public class ScenePlayer {

	@Getter
	private final Scene scene;

	private final List<ScriptBehaviour> behaviours = new ArrayList<>();

	public ScenePlayer(Scene source, Game game, Function<String, GameScript> scriptLoader) {
		scene = source.copy();
		for (Entity entity : scene.all()) {
			String script = entity.getScript();
			if (script != null && !script.isBlank()) {
				ScriptBehaviour behaviour = new ScriptBehaviour(scriptLoader.apply(script),
						entity, scene, game);
				entity.addBehaviour(behaviour);
				behaviours.add(behaviour);
			}
			for (ScriptComponent component : entity.getComponents(ScriptComponent.class)) {
				if (!component.getPath().isBlank()) {
					GameScript loaded = scriptLoader.apply(component.getPath());
					ScriptBehaviour behaviour = new ScriptBehaviour(loaded, entity, scene, game);
					loaded.set("component", component);
					component.setRuntime(behaviour);
					behaviours.add(behaviour);
				}
			}
		}
	}

	/** Loads script paths relative to a project directory, with hot reload. */
	public static Function<String, GameScript> projectScripts(Path projectDir) {
		return script -> GameScript.fromFile(projectDir.resolve(script));
	}

	public List<ScriptBehaviour> getBehaviours() {
		return Collections.unmodifiableList(behaviours);
	}

	public void start() {
		scene.start();
	}

	public void update(long delta) {
		scene.update(delta);
	}

	public void render(Renderer renderer) {
		scene.render(renderer);
	}
}

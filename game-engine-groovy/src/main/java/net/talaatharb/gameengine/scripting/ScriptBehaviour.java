package net.talaatharb.gameengine.scripting;

import lombok.Getter;
import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scene.Behaviour;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;

/**
 * Runs a script as an entity behaviour. The script can read {@code entity}
 * and {@code scene} and may define {@code start()}, {@code update(dt)},
 * {@code render(renderer)}, {@code onTriggerEnter(other)},
 * {@code onTriggerExit(other)} and {@code onDestroy()}.
 */
public class ScriptBehaviour implements Behaviour {

	@Getter
	private final GameScript script;

	@Getter
	private final Entity entity;

	public ScriptBehaviour(GameScript script, Entity entity, Scene scene, Game game) {
		this.script = script;
		this.entity = entity;
		script.set("entity", entity).set("scene", scene).attach(game);
	}

	@Override
	public void start() {
		script.call("start");
	}

	@Override
	public void update(long delta) {
		script.update(delta);
	}

	@Override
	public void render(Renderer renderer) {
		script.render(renderer);
	}

	@Override
	public void onTriggerEnter(Entity other) {
		script.call("onTriggerEnter", other);
	}

	@Override
	public void onTriggerExit(Entity other) {
		script.call("onTriggerExit", other);
	}

	@Override
	public void onDestroy() {
		script.call("onDestroy");
	}
}

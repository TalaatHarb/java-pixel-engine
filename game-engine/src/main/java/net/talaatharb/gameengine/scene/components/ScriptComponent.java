package net.talaatharb.gameengine.scene.components;

import java.util.List;

import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scene.Behaviour;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.ComponentProperty.Kind;
import net.talaatharb.gameengine.scene.Entity;

/**
 * Attaches an additional script to an entity. The script itself is loaded by
 * the scripting module, which sets the {@link #getRuntime() runtime}
 * behaviour; this component forwards its lifecycle calls to it.
 */
@Getter
@Setter
public class ScriptComponent extends Component {
	private String path = "";
	/** The loaded script; runtime state, not saved. */
	private Behaviour runtime;

	@Override
	public List<ComponentProperty> properties() {
		return List.of(ComponentProperty.string("path", Kind.SCRIPT, this::getPath, this::setPath));
	}

	public void setPath(String path) {
		this.path = path == null ? "" : path;
	}

	@Override
	public void start() {
		if (runtime != null) {
			runtime.start();
		}
	}

	@Override
	public void update(long delta) {
		if (runtime != null) {
			runtime.update(delta);
		}
	}

	@Override
	public void render(Renderer renderer) {
		if (runtime != null) {
			runtime.render(renderer);
		}
	}

	@Override
	public void onTriggerEnter(Entity other) {
		if (runtime != null) {
			runtime.onTriggerEnter(other);
		}
	}

	@Override
	public void onTriggerExit(Entity other) {
		if (runtime != null) {
			runtime.onTriggerExit(other);
		}
	}
}

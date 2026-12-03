package net.talaatharb.gameengine.scene;

import java.util.List;

import net.talaatharb.gameengine.graphics.AssetManager;
import net.talaatharb.gameengine.physics.Motion.Rect;

/**
 * A reusable piece of data and behaviour attached to an {@link Entity}.
 * Components declare their saved and editable state as
 * {@link ComponentProperty properties}; everything else is runtime state that
 * is reset when a scene is copied for play mode. Disabled components are
 * neither updated, drawn nor notified of triggers.
 */
public abstract class Component implements Behaviour {

	private Entity entity;
	private boolean enabled = true;

	/** The registered type name used in scene files, by default the simple class name. */
	public String getType() {
		return getClass().getSimpleName();
	}

	/** The saved, editable state of this component, in display order. */
	public abstract List<ComponentProperty> properties();

	public ComponentProperty property(String name) {
		for (ComponentProperty property : properties()) {
			if (property.getName().equals(name)) {
				return property;
			}
		}
		return null;
	}

	/** Component types that should be added alongside this one, e.g. a body needs a collider. */
	public List<String> requiredTypes() {
		return List.of();
	}

	/** Local bounds of what this component draws, relative to the entity, or null. */
	public Rect bounds() {
		return null;
	}

	/** A new component of the same type with the same enabled flag and property values. */
	public Component copy() {
		Component copy = ComponentTypes.create(getType());
		copy.enabled = enabled;
		for (ComponentProperty property : properties()) {
			copy.property(property.getName()).set(property.get());
		}
		return copy;
	}

	public Entity getEntity() {
		return entity;
	}

	void setEntity(Entity entity) {
		this.entity = entity;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	/** The scene the owning entity belongs to, or null when detached. */
	protected Scene scene() {
		return entity == null ? null : entity.getScene();
	}

	/** The scene's assets, or null when there is no scene or no asset manager. */
	protected AssetManager assets() {
		Scene scene = scene();
		return scene == null ? null : scene.getAssets();
	}

	@Override
	public String toString() {
		return getType();
	}
}

package net.talaatharb.gameengine.scene;

import net.talaatharb.gameengine.graphics.Renderer;

/** Runtime logic attached to an entity, such as a script. */
public interface Behaviour {

	default void start() {
	}

	/** Advances the behaviour by delta nanoseconds. */
	default void update(long delta) {
	}

	/** Draws after the entity's shape and before its children. */
	default void render(Renderer renderer) {
	}

	/** Another entity's collider started overlapping this entity's, where at least one is a trigger. */
	default void onTriggerEnter(Entity other) {
	}

	/** A trigger overlap reported by {@link #onTriggerEnter} ended. */
	default void onTriggerExit(Entity other) {
	}

	/** The entity was destroyed with {@link Scene#destroy(Entity)}; it leaves the scene at the end of the frame. */
	default void onDestroy() {
	}
}

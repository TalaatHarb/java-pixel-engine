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
}

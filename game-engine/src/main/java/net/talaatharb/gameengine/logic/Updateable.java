package net.talaatharb.gameengine.logic;

public interface Updateable {

	/** Advances the game by delta nanoseconds. */
	public abstract void update(final long delta);
}

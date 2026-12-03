package net.talaatharb.gameengine.editor;

import java.awt.Component;

import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.AWTInput;

/**
 * A game that is never started: it only supplies input, size and a running
 * flag to scripts while the editor drives the scene from a Swing timer.
 */
class EditorGame extends Game {

	EditorGame(int width, int height, Component component, int zoom) {
		super(height, width, zoom, "editor");
		input = new AWTInput(component, zoom);
	}

	void releaseInput() {
		input.release();
	}

	@Override
	protected void renderGame() {
		// Rendering is driven by the scene view.
	}

	@Override
	public void setup() {
		// Nothing to set up; the scene view owns the window.
	}

	@Override
	public void update(long delta) {
		// The scene player updates the scene.
	}

	@Override
	public void render(Renderer renderer) {
		// The scene player renders the scene.
	}
}

package net.talaatharb.gameengine.sandbox;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.scripting.GameScript;

/** A Swing game whose logic is entirely defined by a Groovy script. */
public class ScriptedSwingGame extends SwingGame {
	private final GameScript script;

	public ScriptedSwingGame(GameScript script, int width, int height, int scale,
			String title) {
		super(height, width, scale, title);
		this.script = script;
	}

	@Override
	public void setup() {
		super.setup();
		startScript();
	}

	void startScript() {
		script.attach(this).reset();
	}

	@Override
	public void update(long delta) {
		// Keep the window closable even while the script is broken.
		if (script.isFailed() && input.getKeyboard().consumeKeyPress(Keyboard.VK_ESCAPE)) {
			stop();
			return;
		}
		script.update(delta);
	}

	@Override
	public void render(Renderer renderer) {
		script.render(renderer);
		SandboxScripts.drawError(renderer, script, width);
	}
}

package net.talaatharb.gameengine.sandbox;

import java.util.List;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.scripting.GameScript;

/** A Java game with Groovy script components attached to it. */
public class HybridDemo extends SwingGame {
	private static final double SPEED = 90;

	/** Shared with scripts, so its fields are public. */
	public static class Player {
		public final int size = 10;
		public double x, y;
	}

	private final Player player = new Player();
	private final List<GameScript> components;

	public HybridDemo() {
		this(List.of(SandboxScripts.load("trail.groovy")));
	}

	HybridDemo(List<GameScript> components) {
		super(180, 320, 3, "Hybrid (Java + Groovy)");
		this.components = components;
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		player.x = (width - player.size) / 2.0;
		player.y = (height - player.size) / 2.0;
		for (GameScript component : components) {
			component.set("player", player).attach(this).reset();
		}
	}

	Player player() {
		return player;
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (keyboard.consumeKeyPress(Keyboard.VK_R)) { reset(); return; }
		double step = SPEED * delta / 1e9;
		double dx = (keyboard.isKeyPressed(Keyboard.VK_RIGHT) ? step : 0)
				- (keyboard.isKeyPressed(Keyboard.VK_LEFT) ? step : 0);
		double dy = (keyboard.isKeyPressed(Keyboard.VK_DOWN) ? step : 0)
				- (keyboard.isKeyPressed(Keyboard.VK_UP) ? step : 0);
		player.x = Math.max(0, Math.min(width - player.size, player.x + dx));
		player.y = Math.max(20, Math.min(height - player.size, player.y + dy));
		components.forEach(component -> component.update(delta));
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, 0x141a26);
		components.forEach(component -> component.render(renderer));
		renderer.fillRec((int) player.x, (int) player.y, player.size, player.size, 0x5fb3f0);
		renderer.text("ARROWS MOVE  R RESET  ESC QUIT", 4, 4, 0x8899b0);
		renderer.text("TRAIL: GROOVY SCRIPT", 4, height - 10, 0x5c6b80);
		for (GameScript component : components) {
			SandboxScripts.drawError(renderer, component, width);
		}
	}
}

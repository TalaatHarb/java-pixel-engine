package net.talaatharb.gameengine.scripting;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Input;
import net.talaatharb.gameengine.input.Keyboard;

class GameScriptTests {
	private static final long STEP = 1_000_000_000L / 60;

	private static class Keys extends Keyboard {
		void down(int key) { setKeyDown(key, true); }
		@Override public void release() { clearKeys(); }
	}

	private static class TestRenderer extends Renderer {
		TestRenderer(int width, int height) {
			super(width, height);
			pixels = new int[width * height];
		}
		int pixel(int x, int y) { return pixels[y * width + x]; }
	}

	private static Game game(Keys keys) {
		Input testInput = new Input() {
			{ keyboard = keys; }
			@Override public void release() { keys.release(); }
		};
		return new Game(10, 20, "test") {
			{ input = testInput; }
			@Override protected void renderGame() { }
			@Override public void setup() { }
			@Override public void update(long delta) { }
			@Override public void render(Renderer renderer) { }
		};
	}

	@Test
	void hooksUseEngineBindingsAndSharedState() {
		Keys keys = new Keys();
		GameScript script = GameScript.fromString("mover", String.join("\n",
				"void reset() { mover = 1; x = width - 18 }",
				"void update(dt) { if (keyboard.isKeyPressed(VK_RIGHT)) x += 1; seconds = dt }",
				"void render(Renderer r) { r.fillRec(x, height - 1, 1, 1, 0xff0000) }"));
		script.attach(game(keys)).reset();
		keys.down(Keyboard.VK_RIGHT);
		script.update(STEP);
		TestRenderer renderer = new TestRenderer(20, 10);
		script.render(renderer);

		assertFalse(script.isFailed(), () -> String.valueOf(script.getLastError()));
		assertEquals(0xff0000, renderer.pixel(3, 9));
		assertEquals(1.0 / 60, (double) script.get("seconds"), 1e-9);
	}

	@Test
	void hotReloadKeepsStateAndSurvivesBrokenEdits(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("counter.groovy");
		Files.writeString(file, "void reset() { n = 0 }\nvoid update(dt) { n += 1 }");
		GameScript script = GameScript.fromFile(file).attach(game(new Keys()));
		script.reset();
		script.update(STEP);
		assertEquals(1, script.get("n"));
		assertFalse(script.reloadIfChanged());

		write(file, "void update(dt) { n += 10 }\nvoid onReload() { reloaded = true }", 10);
		assertTrue(script.reloadIfChanged());
		script.update(STEP);
		assertEquals(11, script.get("n"));
		assertEquals(true, script.get("reloaded"));

		write(file, "void update(dt) { n += ", 20);
		assertFalse(script.reloadIfChanged());
		assertTrue(script.isFailed());
		script.update(STEP);
		assertEquals(21, script.get("n"));
	}

	@Test
	void failingHookIsSuspendedUntilReload(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("broken.groovy");
		Files.writeString(file, "void reset() { calls = 0 }\nvoid update(dt) { calls += 1; width = 5 }");
		GameScript script = GameScript.fromFile(file).attach(game(new Keys()));
		script.reset();
		script.update(STEP);
		script.update(STEP);
		assertTrue(script.isFailed());
		assertEquals(1, script.get("calls"));

		write(file, "void update(dt) { calls += 1 }", 10);
		assertTrue(script.reloadIfChanged());
		script.update(STEP);
		assertFalse(script.isFailed());
		assertEquals(2, script.get("calls"));
	}

	@Test
	void initialCompileErrorRecoversAndResetsOnReload(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("late.groovy");
		Files.writeString(file, "void reset() {");
		GameScript script = GameScript.fromFile(file).attach(game(new Keys()));
		assertTrue(script.isFailed());
		script.update(STEP);

		write(file, "void reset() { ready = true }", 10);
		assertTrue(script.reloadIfChanged());
		assertEquals(true, script.get("ready"));
	}

	private static void write(Path file, String text, int secondsLater) throws Exception {
		FileTime previous = Files.getLastModifiedTime(file);
		Files.writeString(file, text);
		Files.setLastModifiedTime(file, FileTime.fromMillis(previous.toMillis() + secondsLater * 1000L));
	}
}

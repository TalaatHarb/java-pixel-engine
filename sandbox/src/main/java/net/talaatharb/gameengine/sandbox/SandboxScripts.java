package net.talaatharb.gameengine.sandbox;

import java.nio.file.Files;
import java.nio.file.Path;

import lombok.extern.slf4j.Slf4j;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scripting.GameScript;

@Slf4j
final class SandboxScripts {
	private static final Path[] SOURCE_DIRS = {
			Path.of("sandbox", "src", "main", "resources", "scripts"),
			Path.of("src", "main", "resources", "scripts") };

	private SandboxScripts() {
	}

	/** Prefers the source file (hot reloadable) when run from the repository, else the bundled copy. */
	static GameScript load(String fileName) {
		for (Path dir : SOURCE_DIRS) {
			Path file = dir.resolve(fileName);
			if (Files.isRegularFile(file)) {
				log.info("Hot reload enabled for {}", file.toAbsolutePath());
				return GameScript.fromFile(file);
			}
		}
		return GameScript.fromResource("scripts/" + fileName);
	}

	static void drawError(Renderer renderer, GameScript script, int width) {
		if (!script.isFailed()) {
			return;
		}
		renderer.fillRec(0, 0, width, 20, 0x000000);
		renderer.textCentered("SCRIPT ERROR - SEE LOG", width / 2, 2, 0xe94c4c, 1);
		renderer.textCentered(script.isHotReload() ? "FIX AND SAVE TO RELOAD" : script.getName(),
				width / 2, 11, 0xf6e7b0, 1);
	}
}

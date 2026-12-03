package net.talaatharb.gameengine.sandbox;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import lombok.extern.slf4j.Slf4j;
import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.sandbox.simplemousefollower.SimpleSwingMouseFollower;
import net.talaatharb.gameengine.sandbox.simplesquare.SimpleSwingSquare;
import net.talaatharb.gameengine.scripting.GameScript;

@Slf4j
public class Main {

	public static void main(final String[] args) {
		// Games are created lazily so only the selected one loads its resources.
		final Map<String, Supplier<Game>> games = new LinkedHashMap<>();
		final String defaultGame = SimpleSwingSquare.TITLE;
		games.put(SimpleSwingSquare.TITLE, SimpleSwingSquare::new);
		games.put(SimpleSwingMouseFollower.TITLE, SimpleSwingMouseFollower::new);
		games.put("blocks", FallingBlocks::new);
		games.put("pinball", Pinball::new);
		games.put("platformer", Platformer::new);
		games.put("targets", TargetPractice::new);
		games.put("snake", () -> new ScriptedSwingGame(SandboxScripts.load("snake.groovy"),
				240, 188, 3, "Snake (Groovy)"));
		games.put("hybrid", HybridDemo::new);
		games.put("sprites", SpriteDemo::new);
		games.put("shooter", SpaceShooter::new);

		Game game = null;
		if (args != null && args.length >= 2 && "script".equals(args[0])) {
			game = scriptedGame(args);
		} else if (args != null && args.length > 0) {
			final String gameName = args[0];
			log.info("Trying to open game: " + gameName);
			final Supplier<Game> supplier = games.get(gameName);
			if (supplier != null) {
				game = supplier.get();
			} else {
				log.warn("Unable to open game: " + gameName);
			}
		}
		if (game == null) {
			log.info("Opening Default game: " + defaultGame);
			game = games.get(defaultGame).get();
		}

		game.start();
	}

	/** Usage: script &lt;file.groovy&gt; [width height scale] */
	private static Game scriptedGame(final String[] args) {
		final Path file = Path.of(args[1]);
		int width = 320, height = 240, scale = 2;
		if (args.length >= 5) {
			width = Integer.parseInt(args[2]);
			height = Integer.parseInt(args[3]);
			scale = Integer.parseInt(args[4]);
		}
		log.info("Running script game: " + file.toAbsolutePath());
		return new ScriptedSwingGame(GameScript.fromFile(file), width, height, scale,
				file.getFileName().toString());
	}
}

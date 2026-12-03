package net.talaatharb.gameengine.editor;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Input;
import net.talaatharb.gameengine.input.Keyboard;
import net.talaatharb.gameengine.input.Mouse;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;
import net.talaatharb.gameengine.scene.components.SpriteAnimator;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;
import net.talaatharb.gameengine.scripting.SceneIO;
import net.talaatharb.gameengine.scripting.ScenePlayer;

class EditorTests {
	private static final long STEP = 1_000_000_000L / 60;

	@TempDir
	Path dir;

	@Test
	void projectCreatesScenesAndScripts() throws IOException {
		Project project = new Project(dir);
		Path scene = project.defaultScene();
		assertEquals("main.scene.json", scene.getFileName().toString());
		assertEquals("main", Project.displayName(scene));
		Path script = project.createScript("mover");
		assertEquals("scripts/mover.groovy", project.relativize(script));
		assertEquals(java.util.List.of("scripts/mover.groovy"), project.scripts());
		assertTrue(Files.readString(script).contains("void update(dt)"));
		assertThrows(IOException.class, () -> project.createScript("../evil"));
	}

	@Test
	void editingOperationsAreUndoable() throws IOException {
		EditorContext context = new EditorContext(new Project(dir));
		context.setScene(new Scene(), null);

		Entity box = context.addEntity(Shape.RECTANGLE, false);
		Entity dot = context.addEntity(Shape.CIRCLE, false);
		assertSame(dot, context.getSelection());
		assertTrue(context.isDirty());

		dot.setX(100);
		context.indentSelection();
		assertSame(box, dot.getParent());
		assertEquals(100, dot.worldX(), 1e-9);

		context.duplicateSelection();
		assertEquals("Circle 2", context.getSelection().getName());
		assertEquals(2, box.getChildren().size());

		context.undo();
		Scene scene = context.getScene();
		assertEquals(1, scene.find("Rectangle").getChildren().size());
		assertEquals("Circle", context.getSelection().getName());

		context.undo();
		assertEquals(2, context.getScene().getEntities().size());
		context.redo();
		assertEquals(1, context.getScene().getEntities().size());

		context.select(context.getScene().find("Circle"));
		context.deleteSelection();
		assertNull(context.getScene().find("Circle"));
		assertEquals("Rectangle", context.getSelection().getName());
	}

	@Test
	void propertyEditsWithTheSameKeyShareOneUndoStep() throws IOException {
		EditorContext context = new EditorContext(new Project(dir));
		context.setScene(new Scene(), null);
		Entity entity = context.addEntity(Shape.TEXT, false);
		for (String name : new String[] { "S", "Sc", "Score" }) {
			context.checkpoint("name");
			entity.setName(name);
			context.entityChanged(entity);
		}
		context.undo();
		assertEquals("Text", context.getSelection().getName());
	}

	@Test
	void sampleProjectPlays() throws IOException {
		Project project = new Project(Path.of("sample-project"));
		Scene scene = SceneIO.load(project.defaultScene());
		scene.setAssets(EditorContext.projectAssets(project));
		TestKeyboard keys = new TestKeyboard();
		Game game = testGame(scene, keys);
		ScenePlayer player = new ScenePlayer(scene, game, ScenePlayer.projectScripts(project.getRoot()));
		player.start();
		Entity running = player.getScene().find("Player");
		Entity coin = player.getScene().find("Coin");
		running.setX(coin.getX() - 20);
		running.setY(coin.getY());
		keys.press(Keyboard.VK_RIGHT);
		for (int i = 0; i < 60 && "SCORE 0".equals(player.getScene().find("Score").getText()); i++) {
			player.update(STEP);
		}
		player.getBehaviours().forEach(b -> assertFalse(b.getScript().isFailed(),
				() -> b.getScript().getName() + ": " + b.getScript().getLastError()));
		assertTrue(running.getX() > scene.find("Player").getX());
		assertEquals("SCORE 1", player.getScene().find("Score").getText());
		assertEquals("walk", running.getComponent(SpriteAnimator.class).getCurrent());
		assertNotNull(running.getComponent(SpriteRenderer.class).getSprite(), "sprite sheet loads from the project");
		Entity crate = player.getScene().find("Crate");
		assertTrue(crate.getY() > scene.find("Crate").getY(), "rigid body falls");

		keys.press(Keyboard.VK_ESCAPE);
		player.update(STEP);
		assertFalse(game.isRunning());
	}

	private static Game testGame(Scene scene, TestKeyboard keys) {
		return new Game(scene.getHeight(), scene.getWidth(), "test") {
			{
				input = new Input() {
					{
						this.keyboard = keys;
						this.mouse = new Mouse(1) {
							@Override
							public void release() {
							}
						};
					}

					@Override
					public void release() {
					}
				};
			}

			@Override
			protected void renderGame() {
			}

			@Override
			public void setup() {
			}

			@Override
			public void update(long delta) {
			}

			@Override
			public void render(Renderer renderer) {
			}
		};
	}

	@Test
	void shooterSampleSpawnsBulletsThatDestroyEnemies() throws IOException {
		Project project = new Project(Path.of("sample-project"));
		Scene scene = SceneIO.load(project.getScenesDir().resolve("shooter.scene.json"));
		scene.setAssets(EditorContext.projectAssets(project));
		TestKeyboard keys = new TestKeyboard();
		Game game = testGame(scene, keys);
		ScenePlayer player = new ScenePlayer(scene, game, ScenePlayer.projectScripts(project.getRoot()),
				ScenePlayer.projectPrefabs(project.getRoot()));
		player.start();
		Scene running = player.getScene();
		Entity ship = running.findTagged("player");
		running.instantiate("prefabs/enemy.prefab.json", ship.getX(), ship.getY() - 70);
		keys.press(Keyboard.VK_SPACE);
		int maxBullets = 0;
		boolean exploded = false;
		for (int i = 0; i < 240 && ((Number) running.getState().get("score")).intValue() == 0; i++) {
			player.update(STEP);
			maxBullets = Math.max(maxBullets, running.tagged("bullet").size());
			exploded |= !running.tagged("effect").isEmpty();
		}
		player.getBehaviours().forEach(b -> assertFalse(b.getScript().isFailed(),
				() -> b.getScript().getName() + ": " + b.getScript().getLastError()));
		assertTrue(maxBullets > 1, "holding space fires bullet prefabs");
		assertEquals(10, running.getState().get("score"));
		assertTrue(exploded, "a destroyed enemy spawns an explosion prefab");
		player.update(STEP);
		assertEquals("SCORE 10", running.find("Score").getText());
		assertNotNull(ship.getComponent(SpriteRenderer.class).getSprite(), "sprite sheet loads from the project");

		keys.press(Keyboard.VK_ESCAPE);
		player.update(STEP);
		assertFalse(game.isRunning());
	}

	@Test
	void coinQuestPlaysThroughItsScenes() throws IOException {
		Project project = new Project(Path.of("sample-project"));
		EditorContext context = new EditorContext(project);
		context.openScene(project.getScenesDir().resolve("quest_title.scene.json"));
		TestKeyboard keys = new TestKeyboard();
		Game game = testGame(context.getScene(), keys);
		ScenePlayer player = new ScenePlayer(context.getScene(), game, ScenePlayer.projectScripts(project.getRoot()),
				ScenePlayer.projectPrefabs(project.getRoot()), SceneViewPanel.sceneLoader(context));
		player.getScene().setPath(SceneViewPanel.editedScenePath(context));
		assertEquals("scenes/quest_title.scene.json", player.getScene().getPath());
		player.start();
		keys.tap(Keyboard.VK_ENTER);
		player.update(STEP);
		assertEquals("Level 1", player.getScene().getName());
		assertEquals("SCORE 0", player.getScene().find("Score").getText());

		collectCoinsAndExit(player);
		Scene level2 = player.getScene();
		assertEquals("Level 2", level2.getName());
		assertEquals(4, level2.getState().get("score"), "level 1 coins are banked at the exit");
		assertNotNull(level2.find("Player").getComponent(SpriteRenderer.class).getSprite(), "assets carry over");

		Entity hazard = level2.findTagged("hazard");
		level2.findTagged("player").setX(hazard.getX());
		level2.findTagged("player").setY(hazard.getY());
		player.update(STEP);
		assertNotSame(level2, player.getScene(), "touching a hazard restarts the level");
		assertEquals("Level 2", player.getScene().getName());
		assertEquals(2, player.getScene().getState().get("lives"));
		assertEquals(6, player.getScene().tagged("coin").size());

		collectCoinsAndExit(player);
		Scene end = player.getScene();
		assertEquals("The End", end.getName());
		assertEquals("YOU WIN!", end.find("Result").getText());
		assertEquals("SCORE 10", end.find("Final").getText());
		player.getBehaviours().forEach(b -> assertFalse(b.getScript().isFailed(),
				() -> b.getScript().getName() + ": " + b.getScript().getLastError()));
		keys.tap(Keyboard.VK_ENTER);
		player.update(STEP);
		assertEquals("Title", player.getScene().getName());
	}

	private static void collectCoinsAndExit(ScenePlayer player) {
		Scene level = player.getScene();
		Entity hero = level.findTagged("player");
		for (Entity coin : level.tagged("coin")) {
			hero.setX(coin.getX());
			hero.setY(coin.getY());
			player.update(STEP);
			player.update(STEP);
			player.getBehaviours().forEach(b -> assertFalse(b.getScript().isFailed(),
					() -> b.getScript().getName() + ": " + b.getScript().getLastError()));
		}
		assertTrue(level.tagged("coin").isEmpty());
		assertEquals(0x4fd18b, level.findTagged("exit").getColor(), "the exit opens");
		Entity exit = level.findTagged("exit");
		hero.setX(exit.getX());
		hero.setY(exit.getY());
		player.update(STEP);
		assertNotSame(level, player.getScene(), "the open exit loads the next scene");
	}

	@Test
	void selectionSavesAsPrefabThatCanBeEditedAndAdded() throws IOException {
		Project project = Project.create(dir.resolve("prefabs"));
		EditorContext context = new EditorContext(project);
		context.openScene(project.defaultScene());
		Entity hero = context.getScene().find("Player");
		hero.setTag("player");
		hero.addChild(new Entity("Gun", Shape.RECTANGLE));
		context.select(hero);
		String prefab = context.saveSelectionAsPrefab("hero");
		assertEquals("prefabs/hero.prefab.json", prefab);
		assertEquals(java.util.List.of(prefab), project.prefabs());

		Entity added = context.addPrefab(prefab);
		assertEquals("Player 2", added.getName());
		assertEquals("player", added.getTag());
		assertEquals(1, added.getChildren().size());
		assertTrue(context.canUndo());

		context.openScene(project.resolve(prefab));
		assertTrue(context.isEditingPrefab());
		assertEquals("hero (prefab)", context.getTitle());
		context.getScene().getEntities().get(0).setWidth(30);
		context.saveScene();
		assertEquals(30, SceneIO.loadPrefab(project.resolve(prefab)).getWidth());
		context.getScene().add(new Entity("Extra", Shape.RECTANGLE));
		assertThrows(IOException.class, context::saveScene, "a prefab has one top-level entity");
	}

	@Test
	void newProjectHasStarterSceneAndSettings() throws IOException {
		Path root = dir.resolve("My Game");
		Project project = Project.create(root);
		assertTrue(Project.isProject(root));
		Scene scene = SceneIO.load(project.defaultScene());
		assertEquals("scripts/player.groovy", scene.find("Player").getScript());
		assertTrue(Files.isRegularFile(root.resolve("scripts/player.groovy")));
		BuildSettings settings = BuildSettings.load(project);
		assertEquals("My Game", settings.getTitle());
		assertEquals("scenes/main.scene.json", settings.getMainScene());
		assertEquals("my-game", settings.artifactId());
		assertThrows(IOException.class, () -> Project.create(root));

		settings.setVersion("1.0-beta");
		assertThrows(IOException.class, () -> settings.validate(project));
		settings.setVersion("2.1.0");
		settings.setMainScene("scripts/player.groovy");
		assertThrows(IOException.class, () -> settings.validate(project));
	}

	@Test
	void buildGeneratesCompilableMavenProject() throws IOException {
		Project project = Project.create(dir.resolve("game"));
		Files.createDirectories(project.resolve("art"));
		Files.write(project.resolve("art/hero.png"), new byte[] { 1, 2, 3 });
		Files.createDirectories(project.resolve("build"));
		Files.write(project.resolve("build/stale.png"), new byte[] { 1 });
		assertEquals(java.util.List.of("art/hero.png"), project.images());
		project.savePrefab("bullet", new Entity("Bullet", Shape.RECTANGLE));
		BuildSettings settings = BuildSettings.load(project);
		settings.setTitle("Coin: Rush!");
		GameBuilder builder = new GameBuilder(project, settings, message -> { });
		Path maven = builder.generate();

		String pom = Files.readString(maven.resolve("pom.xml"));
		for (String module : GameBuilder.ENGINE_MODULES) {
			assertTrue(pom.contains("<artifactId>" + module + "</artifactId>"), module);
		}
		assertTrue(pom.contains("<artifactId>coin-rush</artifactId>"));
		assertTrue(pom.contains("<app.name>Coin Rush</app.name>"));
		assertTrue(pom.contains("<argument>app-image</argument>"));
		Path resources = maven.resolve("src/main/resources");
		assertTrue(Files.isRegularFile(resources.resolve("scripts/player.groovy")));
		assertTrue(Files.isRegularFile(resources.resolve("art/hero.png")), "images are packaged");
		assertTrue(Files.isRegularFile(resources.resolve("prefabs/bullet.prefab.json")), "prefabs are packaged");
		java.util.Properties game = new java.util.Properties();
		try (java.io.Reader reader = Files.newBufferedReader(resources.resolve("game.properties"))) {
			game.load(reader);
		}
		assertTrue(Files.isRegularFile(resources.resolve(game.getProperty("mainScene"))));

		javax.tools.JavaCompiler compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
		java.io.ByteArrayOutputStream errors = new java.io.ByteArrayOutputStream();
		int exit = compiler.run(null, null, errors, "-d", dir.resolve("classes").toString(), "-cp",
				System.getProperty("java.class.path"), maven.resolve("src/main/java/game/GameMain.java").toString());
		assertEquals(0, exit, errors::toString);

		// A second build regenerates the project from scratch.
		Files.writeString(maven.resolve("stale.txt"), "x");
		builder.generate();
		assertFalse(Files.exists(maven.resolve("stale.txt")));
	}

	private static final class TestKeyboard extends Keyboard {
		void press(int key) {
			setKeyDown(key, true);
		}

		void tap(int key) {
			setKeyDown(key, true);
			setKeyDown(key, false);
		}

		@Override
		public void release() {
		}
	}
}

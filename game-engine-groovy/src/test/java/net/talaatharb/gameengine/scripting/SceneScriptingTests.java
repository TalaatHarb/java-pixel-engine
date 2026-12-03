package net.talaatharb.gameengine.scripting;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;
import net.talaatharb.gameengine.scene.components.BoxCollider;
import net.talaatharb.gameengine.scene.components.RigidBody;
import net.talaatharb.gameengine.scene.components.ScriptComponent;
import net.talaatharb.gameengine.scene.components.ShapeRenderer;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;

class SceneScriptingTests {
	private static final long STEP = 1_000_000_000L / 60;

	private static Scene sampleScene() {
		Scene scene = new Scene();
		scene.setName("Level");
		scene.setBackground(0x102030);
		Entity player = scene.add(new Entity("Player", Shape.RECTANGLE));
		player.setX(10.5);
		player.setColor(0x00ff00);
		player.setScript("scripts/player.groovy");
		Entity label = new Entity("Label", Shape.TEXT);
		label.setText("HI\nTHERE");
		label.setTextScale(2);
		player.addChild(label);
		return scene;
	}

	@Test
	void jsonRoundTripKeepsHierarchyAndProperties() {
		String json = SceneIO.toJson(sampleScene());
		assertTrue(json.contains("\"#00ff00\""));
		Scene loaded = SceneIO.fromJson(json);

		assertEquals("Level", loaded.getName());
		assertEquals(0x102030, loaded.getBackground());
		Entity player = loaded.find("Player");
		assertEquals(10.5, player.getX());
		assertEquals(0x00ff00, player.getColor());
		assertEquals("scripts/player.groovy", player.getScript());
		Entity label = player.getChildren().get(0);
		assertEquals(Shape.TEXT, label.getShape());
		assertEquals("HI\nTHERE", label.getText());
		assertEquals(2, label.getTextScale());
		assertEquals(SceneIO.toJson(loaded), json);
	}

	@Test
	void playerRunsEntityScriptsOnACopy() {
		Scene scene = sampleScene();
		Game game = new Game(180, 320, "test") {
			@Override protected void renderGame() { }
			@Override public void setup() { }
			@Override public void update(long delta) { }
			@Override public void render(Renderer renderer) { }
		};
		ScenePlayer player = new ScenePlayer(scene, game, path -> GameScript.fromString(path,
				String.join("\n",
						"void start() { entity.color = 0xff0000; label = scene.find('Label') }",
						"void update(dt) { entity.x += 60 * dt; label.text = 'X ' + (int) entity.x }")));
		player.start();
		player.update(STEP);

		Entity running = player.getScene().find("Player");
		assertEquals(0xff0000, running.getColor());
		assertEquals(11.5, running.getX(), 1e-6);
		assertEquals("X 11", player.getScene().find("Label").getText());
		assertEquals(10.5, scene.find("Player").getX());
		assertEquals(0x00ff00, scene.find("Player").getColor());
		assertFalse(player.getBehaviours().get(0).getScript().isFailed());
	}

	@Test
	void componentsRoundTripAndScriptComponentsReceiveTriggers() {
		Scene scene = new Scene();
		Entity hero = scene.add(new Entity("Hero", Shape.NONE));
		SpriteRenderer sprite = hero.addComponent(new SpriteRenderer());
		sprite.setImage("sprites/hero.png");
		sprite.setFrame(3);
		sprite.setFlipX(true);
		hero.addComponent(new BoxCollider());
		hero.addComponent(new RigidBody()).setVelocityX(120);
		Entity coin = scene.add(new Entity("Coin", Shape.NONE));
		coin.setX(20);
		coin.addComponent(new BoxCollider()).setTrigger(true);
		ShapeRenderer glow = coin.addComponent(new ShapeRenderer());
		glow.setColor(0xffcc00);
		glow.setEnabled(false);
		coin.addComponent(new ScriptComponent()).setPath("scripts/coin.groovy");

		String json = SceneIO.toJson(scene);
		assertTrue(json.contains("\"type\": \"SpriteRenderer\""), json);
		Scene loaded = SceneIO.fromJson(json);
		SpriteRenderer loadedSprite = loaded.find("Hero").getComponent(SpriteRenderer.class);
		assertEquals("sprites/hero.png", loadedSprite.getImage());
		assertEquals(3, loadedSprite.getFrame());
		assertTrue(loadedSprite.isFlipX());
		assertEquals(120, loaded.find("Hero").getComponent(RigidBody.class).getVelocityX());
		ShapeRenderer loadedGlow = loaded.find("Coin").getComponent(ShapeRenderer.class);
		assertEquals(0xffcc00, loadedGlow.getColor());
		assertFalse(loadedGlow.isEnabled());
		assertEquals(json, SceneIO.toJson(loaded));
		assertThrows(IllegalArgumentException.class, () -> SceneIO.fromJson(
				"{\"entities\": [{\"name\": \"A\", \"components\": [{\"type\": \"Nope\"}]}]}"));

		Game game = new Game(180, 320, "test") {
			@Override protected void renderGame() { }
			@Override public void setup() { }
			@Override public void update(long delta) { }
			@Override public void render(Renderer renderer) { }
		};
		ScenePlayer player = new ScenePlayer(loaded, game, path -> GameScript.fromString(path,
				"void onTriggerEnter(other) { component.enabled = true; entity.visible = other.name != 'Hero' }"));
		player.start();
		for (int i = 0; i < 6; i++) {
			player.update(STEP);
		}
		Entity runningCoin = player.getScene().find("Coin");
		assertFalse(runningCoin.isVisible(), "hero moving into the trigger hides the coin");
		assertTrue(loaded.find("Coin").isVisible());
		assertEquals(1, player.getBehaviours().size());
	}

	@Test
	void scriptsInstantiatePrefabsThatAffectOtherEntities(@TempDir Path dir) throws IOException {
		Entity bullet = new Entity("Bullet", Shape.RECTANGLE);
		bullet.setTag("bullet");
		bullet.setWidth(2);
		bullet.setHeight(4);
		bullet.setScript("bullet.groovy");
		bullet.addComponent(new BoxCollider()).setTrigger(true);
		Files.createDirectories(dir.resolve("prefabs"));
		SceneIO.savePrefab(bullet, dir.resolve("prefabs/bullet.prefab.json"));
		Entity loadedBullet = SceneIO.loadPrefab(dir.resolve("prefabs/bullet.prefab.json"));
		assertEquals("bullet", loadedBullet.getTag());
		assertTrue(loadedBullet.getComponent(BoxCollider.class).isTrigger());

		Scene scene = new Scene();
		Entity ship = scene.add(new Entity("Ship", Shape.RECTANGLE));
		ship.setX(100);
		ship.setY(150);
		ship.setScript("ship.groovy");
		for (int i = 0; i < 3; i++) {
			Entity enemy = scene.add(new Entity("Enemy", Shape.RECTANGLE));
			enemy.setTag("enemy");
			enemy.setX(98 + i * 40);
			enemy.setY(20);
			enemy.setScript("enemy.groovy");
			enemy.addComponent(new BoxCollider());
		}
		Map<String, String> scripts = Map.of(
				"ship.groovy", String.join("\n",
						"cooldown = 0",
						"void update(dt) {",
						"    cooldown -= dt",
						"    if (cooldown <= 0) { cooldown = 0.25; scene.instantiate('prefabs/bullet.prefab.json', entity.x + 7, entity.y - 4) }",
						"}"),
				"bullet.groovy", String.join("\n",
						"void update(dt) { entity.y -= 300 * dt; if (entity.y < 0) entity.destroy() }",
						"void onTriggerEnter(other) {",
						"    if (other.tag == 'enemy') { scene.state.score = (scene.state.score ?: 0) + 10; scene.destroy(other); entity.destroy() }",
						"}"),
				"enemy.groovy", "void onDestroy() { scene.state.destroyed = (scene.state.destroyed ?: 0) + 1 }");
		Game game = new Game(180, 320, "test") {
			@Override protected void renderGame() { }
			@Override public void setup() { }
			@Override public void update(long delta) { }
			@Override public void render(Renderer renderer) { }
		};
		ScenePlayer player = new ScenePlayer(scene, game, path -> GameScript.fromString(path, scripts.get(path)),
				ScenePlayer.projectPrefabs(dir));
		player.start();
		int maxBullets = 0;
		for (int i = 0; i < 120; i++) {
			player.update(STEP);
			maxBullets = Math.max(maxBullets, player.getScene().tagged("bullet").size());
		}
		Scene running = player.getScene();
		assertEquals(10, running.getState().get("score"), "the first bullet hits the enemy above the ship");
		assertEquals(1, running.getState().get("destroyed"));
		assertEquals(2, running.tagged("enemy").size());
		assertTrue(maxBullets > 1, "several bullets fly at once");
		assertTrue(running.tagged("bullet").size() < maxBullets + 1, "off-screen bullets are destroyed");
		assertEquals(1 + running.tagged("bullet").size() + 2, player.getBehaviours().size(),
				"scripts of destroyed entities are released");
		player.getBehaviours().forEach(b -> assertFalse(b.getScript().isFailed(),
				() -> String.valueOf(b.getScript().getLastError())));
		assertEquals(4, scene.all().size(), "the edited scene is untouched");
		assertNull(scene.getState().get("score"));
	}

	@Test
	void scriptsLoadOtherScenesAndKeepSharedState(@TempDir Path dir) throws IOException {
		Files.createDirectories(dir.resolve("scenes"));
		Scene menu = new Scene();
		menu.setName("Menu");
		menu.add(new Entity("Menu", Shape.NONE)).setScript("menu.groovy");
		Scene level = new Scene();
		level.setName("Level");
		level.add(new Entity("Hero", Shape.RECTANGLE)).setScript("level.groovy");
		SceneIO.save(level, dir.resolve("scenes/level.scene.json"));
		Map<String, String> scripts = Map.of(
				"menu.groovy", "void update(dt) { scene.state.coins = 5; scene.load('scenes/level.scene.json') }",
				"level.groovy", String.join("\n",
						"void start() { scene.state.starts = (scene.state.starts ?: 0) + 1 }",
						"void update(dt) { if (scene.state.starts < 3) scene.reload() }"));
		Game game = new Game(180, 320, "test") {
			@Override protected void renderGame() { }
			@Override public void setup() { }
			@Override public void update(long delta) { }
			@Override public void render(Renderer renderer) { }
		};
		ScenePlayer player = new ScenePlayer(menu, game, path -> GameScript.fromString(path, scripts.get(path)),
				null, ScenePlayer.projectScenes(dir));
		player.start();
		player.update(STEP);
		Scene running = player.getScene();
		assertEquals("Level", running.getName());
		assertEquals("scenes/level.scene.json", running.getPath());
		assertTrue(running.isStarted());
		assertEquals(5, running.getState().get("coins"), "state carries over to the loaded scene");
		assertEquals(1, player.getBehaviours().size(), "only the new scene's scripts run");
		for (int i = 0; i < 5; i++) {
			player.update(STEP);
		}
		assertNotSame(running, player.getScene(), "reload plays a fresh copy");
		assertEquals(3, player.getScene().getState().get("starts"));
		assertNull(player.getScene().getRequestedScene());
		player.getBehaviours().forEach(b -> assertFalse(b.getScript().isFailed(),
				() -> String.valueOf(b.getScript().getLastError())));

		ScenePlayer single = new ScenePlayer(menu, game, path -> GameScript.fromString(path, ""));
		single.getScene().load("scenes/level.scene.json");
		assertThrows(IllegalStateException.class, () -> single.update(STEP), "no scene loader");
		assertNull(single.getScene().getRequestedScene(), "a failed request is not retried every frame");
	}
}

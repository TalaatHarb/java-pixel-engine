package net.talaatharb.gameengine.scripting;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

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
}

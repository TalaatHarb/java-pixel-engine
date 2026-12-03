package net.talaatharb.gameengine.scene;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import net.talaatharb.gameengine.graphics.Animation;
import net.talaatharb.gameengine.graphics.AssetManager;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.graphics.TestImages;
import net.talaatharb.gameengine.physics.Motion.Rect;
import net.talaatharb.gameengine.scene.components.BoxCollider;
import net.talaatharb.gameengine.scene.components.RigidBody;
import net.talaatharb.gameengine.scene.components.ShapeRenderer;
import net.talaatharb.gameengine.scene.components.SpriteAnimator;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;

class ComponentTests {
	private static final long SECOND = 1_000_000_000L;
	private static final int RED = 0xffff0000, BLUE = 0xff0000ff, GREEN = 0xff00ff00;

	private static class TestRenderer extends Renderer {
		TestRenderer(int width, int height) {
			super(width, height);
			pixels = new int[width * height];
		}

		int pixel(int x, int y) {
			return pixels[y * width + x];
		}
	}

	private static Scene sceneWithSheet() {
		Scene scene = new Scene();
		scene.setAssets(new AssetManager(
				TestImages.loader(Map.of("hero.png", TestImages.strip(4, RED, BLUE, GREEN))), true, p -> p));
		return scene;
	}

	private static Entity empty(String name, double x, double y) {
		Entity entity = new Entity(name, Shape.NONE);
		entity.setX(x);
		entity.setY(y);
		return entity;
	}

	@Test
	void componentsAreAddedQueriedCopiedAndRemoved() {
		Entity entity = empty("box", 0, 0);
		ShapeRenderer shape = entity.addComponent(new ShapeRenderer());
		shape.setColor(0x123456);
		shape.setEnabled(false);
		BoxCollider collider = (BoxCollider) entity.addComponent("BoxCollider");

		assertSame(shape, entity.getComponent(ShapeRenderer.class));
		assertEquals(List.of(collider), entity.getComponents(BoxCollider.class));
		assertThrows(IllegalArgumentException.class, () -> new Entity().addComponent(shape));

		Entity copy = entity.copy();
		ShapeRenderer copied = copy.getComponent(ShapeRenderer.class);
		assertNotSame(shape, copied);
		assertSame(copy, copied.getEntity());
		assertEquals(0x123456, copied.getColor());
		assertFalse(copied.isEnabled());

		assertTrue(entity.removeComponent(shape));
		assertNull(shape.getEntity());
		assertNull(entity.getComponent(ShapeRenderer.class));
		assertTrue(ComponentTypes.names().containsAll(List.of("ShapeRenderer", "TextRenderer", "SpriteRenderer",
				"SpriteAnimator", "ScriptComponent", "BoxCollider", "RigidBody")));
	}

	@Test
	void propertiesConvertSerializedValues() {
		ShapeRenderer shape = new ShapeRenderer();
		shape.property("color").set("#ff8000");
		shape.property("width").set(99999.0);
		shape.property("offsetX").set("-3");
		assertEquals(0xff8000, shape.getColor());
		assertEquals(4096, shape.getWidth());
		assertEquals(-3, shape.getOffsetX());
		assertEquals("#ff8000", shape.property("color").toJsonValue());
		assertThrows(IllegalArgumentException.class, () -> shape.property("shape").set("TRIANGLE"));
	}

	@Test
	void spriteRendererDrawsSheetCellsAndDefinesBounds() {
		Scene scene = sceneWithSheet();
		Entity hero = scene.add(empty("hero", 2, 1));
		assertEquals(new Rect(0, 0, 16, 16), hero.localBounds(), "empty entity falls back to its size");

		SpriteRenderer sprite = hero.addComponent(new SpriteRenderer());
		sprite.setImage("hero.png");
		sprite.setCellWidth(4);
		sprite.setCellHeight(4);
		sprite.setFrame(1);
		sprite.setOffsetX(1);
		assertEquals(new Rect(1, 0, 4, 4), hero.localBounds());
		assertTrue(hero.contains(3, 1));
		assertFalse(hero.contains(2, 1));

		TestRenderer renderer = new TestRenderer(10, 10);
		scene.render(renderer);
		assertEquals(0x0000ff, renderer.pixel(3, 1));
		assertEquals(0x0000ff, renderer.pixel(6, 4));
		assertEquals(scene.getBackground(), renderer.pixel(7, 1));

		sprite.setImage("missing.png");
		renderer = new TestRenderer(10, 10);
		scene.render(renderer);
		assertEquals(0xff00ff, renderer.pixel(3, 1), "missing images show a placeholder outline");
	}

	@Test
	void spriteAnimatorPlaysClipsOnTheRenderer() {
		List<SpriteAnimator.Clip> clips = SpriteAnimator.parseClips("# comment\nidle: 0\nwalk: 2-1,0 @4 once");
		assertEquals(2, clips.size());
		assertEquals(List.of(2, 1, 0), clips.get(1).frames());
		assertEquals(4, clips.get(1).fps());
		assertEquals(Animation.Mode.ONCE, clips.get(1).mode());
		assertThrows(IllegalArgumentException.class, () -> SpriteAnimator.parseClips("walk 1-2"));

		Scene scene = sceneWithSheet();
		Entity hero = scene.add(empty("hero", 0, 0));
		SpriteRenderer sprite = hero.addComponent(new SpriteRenderer());
		sprite.setImage("hero.png");
		sprite.setCellWidth(4);
		sprite.setCellHeight(4);
		SpriteAnimator animator = hero.addComponent(new SpriteAnimator());
		animator.setClips("idle: 0\nwalk: 1-2 @4");
		animator.setInitial("walk");
		scene.start();
		assertEquals("walk", animator.getCurrent());
		assertEquals(BLUE, sprite.getSprite().pixel(0, 0));

		scene.update(SECOND / 4);
		assertEquals(GREEN, sprite.getSprite().pixel(0, 0));

		animator.play("idle");
		assertEquals(RED, sprite.getSprite().pixel(0, 0));
	}

	@Test
	void triggersReportEnterAndExitToBehaviours() {
		Scene scene = new Scene();
		Entity player = scene.add(empty("player", 0, 0));
		player.addComponent(new BoxCollider());
		Entity coin = scene.add(empty("coin", 40, 0));
		coin.addComponent(new BoxCollider()).setTrigger(true);
		Entity wall = scene.add(empty("wall", 0, 0));
		wall.addComponent(new BoxCollider());

		List<String> events = new ArrayList<>();
		coin.addBehaviour(new Behaviour() {
			@Override
			public void onTriggerEnter(Entity other) {
				events.add("enter " + other.getName());
			}

			@Override
			public void onTriggerExit(Entity other) {
				events.add("exit " + other.getName());
			}
		});

		scene.update(1);
		assertEquals(List.of(), events, "solid colliders do not trigger each other");
		player.setX(30);
		scene.update(1);
		scene.update(1);
		player.setX(60);
		scene.update(1);
		assertEquals(List.of("enter player", "exit player"), events);
	}

	@Test
	void rigidBodyFallsAndLandsOnSolidColliders() {
		Scene scene = new Scene();
		Entity ground = scene.add(empty("ground", 0, 50));
		ground.setWidth(100);
		ground.addComponent(new BoxCollider());
		Entity crate = scene.add(empty("crate", 10, 0));
		RigidBody body = crate.addComponent(new RigidBody());
		crate.addComponent(new BoxCollider());
		body.setGravity(400);
		assertEquals(List.of("BoxCollider"), body.requiredTypes());

		for (int i = 0; i < 120; i++) {
			scene.update(SECOND / 60);
		}
		assertEquals(34, crate.getY(), 1e-9);
		assertTrue(body.isGrounded());
		assertEquals(0, body.getVelocityY(), 50);
	}
}

package net.talaatharb.gameengine.scene;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scene.components.BoxCollider;

class SceneTests {

	private static class TestRenderer extends Renderer {
		TestRenderer(int width, int height) {
			super(width, height);
			pixels = new int[width * height];
		}
		int pixel(int x, int y) { return pixels[y * width + x]; }
	}

	private static Entity entity(String name, double x, double y, int size) {
		Entity entity = new Entity(name, Shape.RECTANGLE);
		entity.setX(x);
		entity.setY(y);
		entity.setWidth(size);
		entity.setHeight(size);
		return entity;
	}

	@Test
	void childrenUseParentRelativePositionsAndPickTopmost() {
		Scene scene = new Scene();
		Entity parent = scene.add(entity("parent", 10, 10, 20));
		Entity child = entity("child", 5, 5, 4);
		child.setColor(0xff0000);
		parent.addChild(child);

		assertEquals(15, child.worldX());
		assertSame(child, scene.entityAt(16, 16));
		assertSame(parent, scene.entityAt(25, 25));
		assertNull(scene.entityAt(5, 5));

		TestRenderer renderer = new TestRenderer(40, 40);
		scene.render(renderer);
		assertEquals(0xff0000, renderer.pixel(16, 16));
		assertEquals(0xffffff, renderer.pixel(25, 25));

		parent.setVisible(false);
		assertNull(scene.entityAt(16, 16));
	}

	@Test
	void reorderingAndReparentingKeepTreeConsistent() {
		Scene scene = new Scene();
		Entity a = scene.add(entity("a", 0, 0, 1));
		Entity b = scene.add(entity("b", 0, 0, 1));
		Entity c = scene.add(entity("c", 0, 0, 1));
		scene.getRoot().addChild(3, a);
		assertEquals("[b, c, a]", scene.getEntities().toString());

		b.addChild(c);
		assertEquals("[b, a]", scene.getEntities().toString());
		assertSame(b, c.getParent());
		assertThrows(IllegalArgumentException.class, () -> c.addChild(b));
		assertSame(c, scene.find("c"));
	}

	@Test
	void copyIsIndependentAndDropsBehaviours() {
		Scene scene = new Scene();
		Entity parent = scene.add(entity("parent", 1, 2, 3));
		parent.addChild(entity("child", 0, 0, 1));
		parent.addBehaviour(new Behaviour() { });

		Scene copy = scene.copy();
		Entity copied = copy.find("parent");
		copied.setX(50);
		copy.find("child").setName("renamed");

		assertEquals(1, parent.getX());
		assertNotNull(scene.find("child"));
		assertTrue(copied.getBehaviours().isEmpty());
		assertSame(copied, copy.find("renamed").getParent());
	}

	@Test
	void prefabInstancesSpawnStartAndAreDestroyedAtEndOfFrame() {
		Entity bullet = entity("Bullet", 0, 0, 2);
		bullet.setTag("bullet");
		BoxCollider trigger = bullet.addComponent(new BoxCollider());
		trigger.setTrigger(true);
		Entity enemy = entity("Enemy", 50, 0, 10);
		enemy.setTag("enemy");
		enemy.addComponent(new BoxCollider());

		Scene scene = new Scene();
		scene.setPrefabs(Map.of("bullet", bullet, "enemy", enemy)::get);
		List<String> events = new ArrayList<>();
		scene.addSpawnListener(spawned -> spawned.addBehaviour(new Behaviour() {
			@Override
			public void start() {
				events.add("start " + spawned.getName());
			}

			@Override
			public void update(long delta) {
				if (spawned.hasTag("bullet")) {
					spawned.setX(spawned.getX() + 10);
				}
			}

			@Override
			public void onTriggerEnter(Entity other) {
				if (other.hasTag(spawned.getTag())) {
					return;
				}
				events.add(spawned.getName() + " hit " + other.getName());
				spawned.destroy();
			}

			@Override
			public void onDestroy() {
				events.add("destroy " + spawned.getName());
			}
		}));
		scene.start();
		Entity target = scene.instantiate("enemy");
		Entity first = scene.instantiate("bullet", 0, 4);
		Entity second = scene.instantiate("bullet", 0, 4);
		second.setName("Bullet 2");

		assertNotSame(bullet, first);
		assertEquals(4, first.getY());
		assertEquals(List.of("start Enemy", "start Bullet", "start Bullet"), events);
		assertEquals(List.of(first, second), scene.tagged("bullet"));
		assertThrows(IllegalArgumentException.class, () -> scene.instantiate("missing"));

		for (int i = 0; i < 5; i++) {
			scene.update(1);
		}
		// Both bullets hit in the same frame; each reports the hit, destroys itself and leaves the scene.
		assertEquals(List.of("start Enemy", "start Bullet", "start Bullet", "Enemy hit Bullet",
				"destroy Enemy", "Bullet hit Enemy", "destroy Bullet"), events.subList(0, 7));
		assertTrue(target.isDestroyed());
		assertNull(target.getScene());
		assertTrue(scene.tagged("enemy").isEmpty());
		assertFalse(events.contains("Bullet 2 hit Enemy"), "destroyed entities stop colliding");
	}
}

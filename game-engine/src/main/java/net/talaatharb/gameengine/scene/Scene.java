package net.talaatharb.gameengine.scene;

import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.Renderer;

/** A tree of entities under an invisible root, drawn over a background color. */
@Getter
@Setter
public class Scene {
	private String name = "Scene";
	private int width = 320;
	private int height = 180;
	private int background = 0x141a26;

	@Setter(AccessLevel.NONE)
	private final Entity root = new Entity("root", Shape.RECTANGLE);

	public List<Entity> getEntities() {
		return root.getChildren();
	}

	public Entity add(Entity entity) {
		root.addChild(entity);
		return entity;
	}

	public boolean isRoot(Entity entity) {
		return entity == root;
	}

	/** All entities in render order. */
	public List<Entity> all() {
		return root.descendants();
	}

	public Entity find(String entityName) {
		for (Entity entity : root.getChildren()) {
			Entity found = entity.find(entityName);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** The topmost visible entity whose bounds contain the point, or null. */
	public Entity entityAt(double px, double py) {
		List<Entity> entities = all();
		for (int i = entities.size() - 1; i >= 0; i--) {
			Entity entity = entities.get(i);
			if (entity.isVisibleInHierarchy() && entity.contains(px, py)) {
				return entity;
			}
		}
		return null;
	}

	public void start() {
		root.getChildren().forEach(Entity::start);
	}

	public void update(long delta) {
		for (Entity entity : List.copyOf(root.getChildren())) {
			entity.update(delta);
		}
	}

	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, background);
		for (Entity entity : List.copyOf(root.getChildren())) {
			entity.render(renderer);
		}
	}

	/** A deep copy for play mode; behaviours are not copied. */
	public Scene copy() {
		Scene copy = new Scene();
		copy.name = name;
		copy.width = width;
		copy.height = height;
		copy.background = background;
		for (Entity entity : root.getChildren()) {
			copy.add(entity.copy());
		}
		return copy;
	}
}

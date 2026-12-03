package net.talaatharb.gameengine.scene;

import java.util.ArrayList;
import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.AssetManager;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scene.components.BoxCollider;

/** A tree of entities under an invisible root, drawn over a background color. */
@Getter
@Setter
public class Scene {
	private String name = "Scene";
	private int width = 320;
	private int height = 180;
	private int background = 0x141a26;

	/** Loads images for components such as sprite renderers; runtime state, not saved. */
	private AssetManager assets;

	@Setter(AccessLevel.NONE)
	private final Entity root = new Entity("root", Shape.RECTANGLE);

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private List<ColliderPair> touching = new ArrayList<>();

	public Scene() {
		root.owner = this;
	}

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
		updateTriggers();
	}

	private record ColliderPair(BoxCollider a, BoxCollider b) {
		boolean matches(BoxCollider x, BoxCollider y) {
			return a == x && b == y || a == y && b == x;
		}
	}

	/** Reports enter/exit when colliders on different entities, one of them a trigger, start or stop overlapping. */
	private void updateTriggers() {
		List<BoxCollider> colliders = new ArrayList<>();
		for (Entity entity : all()) {
			if (entity.isVisibleInHierarchy()) {
				for (BoxCollider collider : entity.getComponents(BoxCollider.class)) {
					if (collider.isEnabled()) {
						colliders.add(collider);
					}
				}
			}
		}
		List<ColliderPair> current = new ArrayList<>();
		for (int i = 0; i < colliders.size(); i++) {
			for (int j = i + 1; j < colliders.size(); j++) {
				BoxCollider a = colliders.get(i), b = colliders.get(j);
				if (a.getEntity() != b.getEntity() && (a.isTrigger() || b.isTrigger()) && a.overlaps(b)) {
					current.add(new ColliderPair(a, b));
				}
			}
		}
		List<ColliderPair> previous = touching;
		touching = current;
		for (ColliderPair old : previous) {
			if (current.stream().noneMatch(p -> p.matches(old.a, old.b))) {
				dispatch(old, false);
			}
		}
		for (ColliderPair pair : current) {
			if (previous.stream().noneMatch(p -> p.matches(pair.a, pair.b))) {
				dispatch(pair, true);
			}
		}
	}

	private void dispatch(ColliderPair pair, boolean enter) {
		Entity a = pair.a.getEntity(), b = pair.b.getEntity();
		if (a == null || b == null) {
			return;
		}
		if (a.getScene() == this) {
			if (enter) a.triggerEnter(b); else a.triggerExit(b);
		}
		if (b.getScene() == this) {
			if (enter) b.triggerEnter(a); else b.triggerExit(a);
		}
	}

	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, background);
		for (Entity entity : List.copyOf(root.getChildren())) {
			entity.render(renderer);
		}
	}

	/** A deep copy for play mode; behaviours and runtime component state are not copied. */
	public Scene copy() {
		Scene copy = new Scene();
		copy.assets = assets;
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

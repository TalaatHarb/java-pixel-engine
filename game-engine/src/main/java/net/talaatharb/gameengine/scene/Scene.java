package net.talaatharb.gameengine.scene;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.AssetManager;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.scene.components.BoxCollider;

/**
 * A tree of entities under an invisible root, drawn over a background color.
 * While playing, entities can be created from prefabs with
 * {@link #instantiate(String, double, double)} and removed with
 * {@link #destroy(Entity)}, and scripts can switch to another scene with
 * {@link #load(String)}.
 */
@Getter
@Setter
public class Scene {
	private String name = "Scene";
	private int width = 320;
	private int height = 180;
	private int background = 0x141a26;

	/** Loads images for components such as sprite renderers; runtime state, not saved. */
	private AssetManager assets;

	/** Loads prefab templates by path for {@link #instantiate}; runtime state, not saved. */
	private Function<String, Entity> prefabs;

	/** The scene file this scene was loaded from, e.g. "scenes/level1.scene.json"; used by {@link #reload()}; not saved. */
	private String path;

	/** The scene file requested with {@link #load(String)}, or null; the player switches after the frame. */
	@Setter(AccessLevel.NONE)
	private String requestedScene;

	/** Values shared by all scripts while playing, e.g. {@code scene.state.score}; not saved. */
	@Setter(AccessLevel.NONE)
	private Map<String, Object> state = new HashMap<>();

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private final List<Consumer<Entity>> spawnListeners = new CopyOnWriteArrayList<>();

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private final List<Entity> pendingDestroy = new ArrayList<>();

	/** True after {@link #start()}; spawned entities start immediately. */
	@Setter(AccessLevel.NONE)
	private boolean started;

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private boolean updating;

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

	/** Entities (at any depth) with the given tag, in render order, excluding destroyed ones. */
	public List<Entity> tagged(String tag) {
		List<Entity> result = new ArrayList<>();
		for (Entity entity : all()) {
			if (entity.hasTag(tag) && !entity.isDestroyed()) {
				result.add(entity);
			}
		}
		return result;
	}

	/** The first entity with the tag, or null. */
	public Entity findTagged(String tag) {
		List<Entity> found = tagged(tag);
		return found.isEmpty() ? null : found.get(0);
	}

	/**
	 * Asks the scene player to replace this scene with another scene file after
	 * the current frame. {@link #getState() state} is carried over to the new scene.
	 */
	public void load(String scenePath) {
		if (scenePath == null || scenePath.isBlank()) {
			throw new IllegalArgumentException("A scene path is required");
		}
		requestedScene = scenePath;
	}

	/** Returns and clears the pending {@link #load(String)} request; used by scene players. */
	public String takeRequestedScene() {
		String requested = requestedScene;
		requestedScene = null;
		return requested;
	}

	/** Restarts this scene from its file after the current frame, keeping {@link #getState() state}. */
	public void reload() {
		if (path == null) {
			throw new IllegalStateException("This scene was not loaded from a file");
		}
		load(path);
	}

	/** Called with every entity added by {@link #spawn(Entity)}, before it starts; players attach scripts here. */
	public void addSpawnListener(Consumer<Entity> listener) {
		spawnListeners.add(listener);
	}

	/** Creates an instance of a prefab at its saved position. */
	public Entity instantiate(String prefab) {
		return spawn(prefabCopy(prefab));
	}

	/** Creates an instance of a prefab at a scene position. */
	public Entity instantiate(String prefab, double x, double y) {
		Entity entity = prefabCopy(prefab);
		entity.setX(x);
		entity.setY(y);
		return spawn(entity);
	}

	private Entity prefabCopy(String prefab) {
		if (prefabs == null) {
			throw new IllegalStateException("This scene has no prefab loader; cannot instantiate " + prefab);
		}
		Entity template = prefabs.apply(prefab);
		if (template == null) {
			throw new IllegalArgumentException("Prefab not found: " + prefab);
		}
		return template.copy();
	}

	/**
	 * Adds an entity to the top level of the scene, notifies spawn listeners and,
	 * once the scene has started, starts it. Spawned entities update from the next frame.
	 */
	public Entity spawn(Entity entity) {
		add(entity);
		spawnListeners.forEach(listener -> listener.accept(entity));
		if (started) {
			entity.start();
		}
		return entity;
	}

	/**
	 * Destroys an entity and its children: they get {@code onDestroy()} now, stop
	 * updating, rendering and colliding, and are removed at the end of the frame
	 * (or immediately when called outside {@link #update(long)}).
	 */
	public void destroy(Entity entity) {
		if (entity == null || isRoot(entity) || entity.isDestroyed()) {
			return;
		}
		entity.markDestroyed();
		pendingDestroy.add(entity);
		if (!updating) {
			removeDestroyed();
		}
	}

	private void removeDestroyed() {
		while (!pendingDestroy.isEmpty()) {
			pendingDestroy.remove(pendingDestroy.size() - 1).detach();
		}
	}

	public void start() {
		started = true;
		root.getChildren().forEach(Entity::start);
	}

	public void update(long delta) {
		updating = true;
		try {
			for (Entity entity : List.copyOf(root.getChildren())) {
				entity.update(delta);
			}
			updateTriggers();
		} finally {
			updating = false;
			removeDestroyed();
		}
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
			if (entity.isVisibleInHierarchy() && !entity.isDestroyed()) {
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
		// Entities destroyed earlier this frame take part in no new overlaps; one that
		// destroys itself in its callback (e.g. a bullet) still reports the hit to the other.
		if (enter && (a.isDestroyed() || b.isDestroyed())) {
			return;
		}
		if (a.getScene() == this && !a.isDestroyed()) {
			if (enter) a.triggerEnter(b); else a.triggerExit(b);
		}
		if (b.getScene() == this && !b.isDestroyed()) {
			if (enter) b.triggerEnter(a); else b.triggerExit(a);
		}
	}

	public void render(Renderer renderer) {
		renderer.fillRec(0, 0, width, height, background);
		for (Entity entity : List.copyOf(root.getChildren())) {
			entity.render(renderer);
		}
	}

	/** A deep copy for play mode; behaviours, state and runtime component state are not copied. */
	public Scene copy() {
		Scene copy = new Scene();
		copy.assets = assets;
		copy.prefabs = prefabs;
		copy.path = path;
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

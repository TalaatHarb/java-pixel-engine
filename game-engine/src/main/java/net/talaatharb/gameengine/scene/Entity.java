package net.talaatharb.gameengine.scene;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.Animator;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.graphics.Sprite;
import net.talaatharb.gameengine.physics.Collision;
import net.talaatharb.gameengine.physics.Motion.Rect;

/**
 * A node in a scene. Positions are relative to the parent; a hidden entity
 * also hides its children.
 */
@Getter
@Setter
public class Entity {
	private String name = "Entity";
	/** Free-form label for finding groups of entities, e.g. "enemy"; see {@link Scene#tagged(String)}. */
	private String tag = "";
	private Shape shape = Shape.RECTANGLE;
	private double x;
	private double y;
	private int width = 16;
	private int height = 16;
	private int color = 0xffffff;
	private String text = "";
	private int textScale = 1;
	private boolean visible = true;
	/** Project-relative path of the entity's script, or null. */
	private String script;
	/**
	 * Image drawn instead of the shape when no animator frame is available.
	 * Sprites are runtime state and are not saved with scenes.
	 */
	private Sprite sprite;
	/** Advanced on update; its current frame is drawn instead of the shape. */
	private Animator animator;
	private boolean flipX;
	private boolean flipY;

	@Setter(AccessLevel.NONE)
	private Entity parent;

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private final List<Entity> children = new ArrayList<>();

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private final List<Behaviour> behaviours = new ArrayList<>();

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private final List<Component> components = new ArrayList<>();

	/** Set on a scene's root entity only. */
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	Scene owner;

	/** True once destroyed; the entity stops updating and leaves its scene at the end of the frame. */
	@Setter(AccessLevel.NONE)
	private boolean destroyed;

	public Entity() {
	}

	public Entity(String name, Shape shape) {
		this.name = name;
		this.shape = shape;
	}

	public void setTag(String tag) {
		this.tag = tag == null ? "" : tag;
	}

	public boolean hasTag(String value) {
		return tag.equals(value);
	}

	/**
	 * Destroys this entity: it leaves its scene at the end of the current frame
	 * (immediately outside an update), after its behaviours and components get
	 * {@code onDestroy()}.
	 */
	public void destroy() {
		Scene scene = getScene();
		if (scene != null) {
			scene.destroy(this);
		} else if (!destroyed) {
			markDestroyed();
			detach();
		}
	}

	/** Flags this entity and its descendants and notifies their behaviours and components once. */
	void markDestroyed() {
		if (destroyed) {
			return;
		}
		destroyed = true;
		new ArrayList<>(behaviours).forEach(Behaviour::onDestroy);
		new ArrayList<>(components).forEach(Behaviour::onDestroy);
		new ArrayList<>(children).forEach(Entity::markDestroyed);
	}

	public List<Entity> getChildren() {
		return Collections.unmodifiableList(children);
	}

	public void addChild(Entity child) {
		addChild(children.size(), child);
	}

	/** Moves child under this entity at index, detaching it from its previous parent. */
	public void addChild(int index, Entity child) {
		for (Entity e = this; e != null; e = e.parent) {
			if (e == child) {
				throw new IllegalArgumentException("An entity cannot be its own descendant");
			}
		}
		if (child.parent == this && children.indexOf(child) < index) {
			index--;
		}
		child.detach();
		children.add(Math.max(0, Math.min(index, children.size())), child);
		child.parent = this;
	}

	public void detach() {
		if (parent != null) {
			parent.children.remove(this);
			parent = null;
		}
	}

	public int indexInParent() {
		return parent == null ? -1 : parent.children.indexOf(this);
	}

	public List<Behaviour> getBehaviours() {
		return Collections.unmodifiableList(behaviours);
	}

	public void addBehaviour(Behaviour behaviour) {
		behaviours.add(behaviour);
	}

	public void clearBehaviours() {
		behaviours.clear();
	}

	// ---- components ----------------------------------------------------------

	public List<Component> getComponents() {
		return Collections.unmodifiableList(components);
	}

	public <T extends Component> T addComponent(T component) {
		return addComponent(components.size(), component);
	}

	/** Inserts a component at index; a component belongs to one entity at a time. */
	public <T extends Component> T addComponent(int index, T component) {
		Entity current = component.getEntity();
		if (current != null && current != this) {
			throw new IllegalArgumentException(component + " already belongs to " + current);
		}
		components.remove(component);
		components.add(Math.max(0, Math.min(index, components.size())), component);
		component.setEntity(this);
		return component;
	}

	/** Creates and adds a registered component type, e.g. {@code addComponent("BoxCollider")}. */
	public Component addComponent(String type) {
		return addComponent(ComponentTypes.create(type));
	}

	public boolean removeComponent(Component component) {
		boolean removed = components.remove(component);
		if (removed) {
			component.setEntity(null);
		}
		return removed;
	}

	/** The first component of the given class (or a subclass), or null. */
	public <T extends Component> T getComponent(Class<T> type) {
		for (Component component : components) {
			if (type.isInstance(component)) {
				return type.cast(component);
			}
		}
		return null;
	}

	public <T extends Component> List<T> getComponents(Class<T> type) {
		List<T> result = new ArrayList<>();
		for (Component component : components) {
			if (type.isInstance(component)) {
				result.add(type.cast(component));
			}
		}
		return result;
	}

	public boolean hasComponent(Class<? extends Component> type) {
		return getComponent(type) != null;
	}

	/** The scene containing this entity, or null when it is not attached to one. */
	public Scene getScene() {
		Entity top = this;
		while (top.parent != null) {
			top = top.parent;
		}
		return top.owner;
	}

	public double worldX() {
		return parent == null ? x : parent.worldX() + x;
	}

	public double worldY() {
		return parent == null ? y : parent.worldY() + y;
	}

	public int boundsWidth() {
		return shape == Shape.TEXT ? Renderer.textWidth(text, textScale) : width;
	}

	public int boundsHeight() {
		if (shape != Shape.TEXT) {
			return height;
		}
		int lines = text.isEmpty() ? 0 : (int) text.chars().filter(c -> c == '\n').count() + 1;
		return lines == 0 ? 0 : (lines * 8 - 1) * textScale;
	}

	/**
	 * Bounds of everything this entity draws, relative to its position: the
	 * shape (or sprite for NONE) united with enabled component bounds. An empty
	 * entity falls back to its width and height; null when nothing has area.
	 */
	public Rect localBounds() {
		double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
		double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
		List<Rect> parts = new ArrayList<>();
		if (shape != Shape.NONE) {
			addRect(parts, 0, 0, boundsWidth(), boundsHeight());
		} else {
			Sprite image = displayedSprite();
			if (image != null) {
				addRect(parts, 0, 0, image.getWidth(), image.getHeight());
			}
		}
		for (Component component : components) {
			if (component.isEnabled()) {
				Rect bounds = component.bounds();
				if (bounds != null) {
					parts.add(bounds);
				}
			}
		}
		if (parts.isEmpty()) {
			if (shape == Shape.NONE) {
				addRect(parts, 0, 0, width, height);
			}
			if (parts.isEmpty()) {
				return null;
			}
		}
		for (Rect r : parts) {
			minX = Math.min(minX, r.x());
			minY = Math.min(minY, r.y());
			maxX = Math.max(maxX, r.x() + r.width());
			maxY = Math.max(maxY, r.y() + r.height());
		}
		return new Rect(minX, minY, maxX - minX, maxY - minY);
	}

	private static void addRect(List<Rect> parts, double x, double y, double w, double h) {
		if (w > 0 && h > 0) {
			parts.add(new Rect(x, y, w, h));
		}
	}

	/** {@link #localBounds()} in world coordinates, or null. */
	public Rect worldBounds() {
		Rect local = localBounds();
		return local == null ? null
				: new Rect(worldX() + local.x(), worldY() + local.y(), local.width(), local.height());
	}

	public boolean contains(double px, double py) {
		Rect r = worldBounds();
		return r != null && px >= r.x() && py >= r.y() && px < r.x() + r.width() && py < r.y() + r.height();
	}

	public boolean overlaps(Entity other) {
		Rect a = worldBounds(), b = other.worldBounds();
		return a != null && b != null
				&& Collision.rectangles(a.x(), a.y(), a.width(), a.height(), b.x(), b.y(), b.width(), b.height());
	}

	public boolean isVisibleInHierarchy() {
		for (Entity e = this; e != null; e = e.parent) {
			if (!e.visible) {
				return false;
			}
		}
		return true;
	}

	/** This entity's descendants in render order, excluding itself. */
	public List<Entity> descendants() {
		List<Entity> result = new ArrayList<>();
		collect(result);
		return result;
	}

	private void collect(List<Entity> result) {
		for (Entity child : children) {
			result.add(child);
			child.collect(result);
		}
	}

	/** Finds this entity or a descendant by name, depth first. */
	public Entity find(String entityName) {
		if (entityName.equals(name)) {
			return this;
		}
		for (Entity child : children) {
			Entity found = child.find(entityName);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	public void start() {
		new ArrayList<>(behaviours).forEach(Behaviour::start);
		new ArrayList<>(components).forEach(Behaviour::start);
		new ArrayList<>(children).forEach(Entity::start);
	}

	/** Notifies behaviours and enabled components that a trigger overlap began. */
	public void triggerEnter(Entity other) {
		for (Behaviour behaviour : new ArrayList<>(behaviours)) {
			if (!destroyed) {
				behaviour.onTriggerEnter(other);
			}
		}
		for (Component component : new ArrayList<>(components)) {
			if (!destroyed && component.isEnabled()) {
				component.onTriggerEnter(other);
			}
		}
	}

	/** Notifies behaviours and enabled components that a trigger overlap ended. */
	public void triggerExit(Entity other) {
		new ArrayList<>(behaviours).forEach(b -> b.onTriggerExit(other));
		for (Component component : new ArrayList<>(components)) {
			if (component.isEnabled()) {
				component.onTriggerExit(other);
			}
		}
	}

	/** The animator's current frame, else the sprite, else null when the shape is drawn. */
	public Sprite displayedSprite() {
		Sprite frame = animator == null ? null : animator.getFrame();
		return frame != null ? frame : sprite;
	}

	public void update(long delta) {
		if (destroyed) {
			return;
		}
		if (animator != null) {
			animator.update(delta);
		}
		new ArrayList<>(behaviours).forEach(b -> {
			if (!destroyed) {
				b.update(delta);
			}
		});
		for (Component component : new ArrayList<>(components)) {
			if (!destroyed && component.isEnabled() && component.getEntity() == this) {
				component.update(delta);
			}
		}
		new ArrayList<>(children).forEach(c -> c.update(delta));
	}

	public void render(Renderer renderer) {
		if (!visible || destroyed) {
			return;
		}
		int wx = (int) Math.floor(worldX());
		int wy = (int) Math.floor(worldY());
		Sprite image = displayedSprite();
		if (image != null) {
			renderer.sprite(image, wx, wy, flipX, flipY);
		} else switch (shape) {
		case CIRCLE:
			int radius = Math.min(width, height) / 2;
			renderer.fillCircle(wx + width / 2, wy + height / 2, radius, color);
			break;
		case TEXT:
			renderer.text(text, wx, wy, color, textScale);
			break;
		case NONE:
			break;
		default:
			renderer.fillRec(wx, wy, width, height, color);
		}
		for (Component component : new ArrayList<>(components)) {
			if (component.isEnabled()) {
				component.render(renderer);
			}
		}
		for (Behaviour behaviour : new ArrayList<>(behaviours)) {
			behaviour.render(renderer);
		}
		for (Entity child : new ArrayList<>(children)) {
			child.render(renderer);
		}
	}

	/** A deep copy of this entity, its components and children, without parent or behaviours. */
	public Entity copy() {
		Entity copy = new Entity(name, shape);
		copy.tag = tag;
		copy.x = x;
		copy.y = y;
		copy.width = width;
		copy.height = height;
		copy.color = color;
		copy.text = text;
		copy.textScale = textScale;
		copy.visible = visible;
		copy.script = script;
		copy.sprite = sprite;
		copy.animator = animator == null ? null : animator.copy();
		copy.flipX = flipX;
		copy.flipY = flipY;
		for (Component component : components) {
			copy.addComponent(component.copy());
		}
		for (Entity child : children) {
			copy.addChild(child.copy());
		}
		return copy;
	}

	@Override
	public String toString() {
		return name;
	}
}

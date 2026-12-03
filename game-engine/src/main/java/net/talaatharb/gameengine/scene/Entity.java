package net.talaatharb.gameengine.scene;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.physics.Collision;

/**
 * A node in a scene. Positions are relative to the parent; a hidden entity
 * also hides its children.
 */
@Getter
@Setter
public class Entity {
	private String name = "Entity";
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

	@Setter(AccessLevel.NONE)
	private Entity parent;

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private final List<Entity> children = new ArrayList<>();

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private final List<Behaviour> behaviours = new ArrayList<>();

	public Entity() {
	}

	public Entity(String name, Shape shape) {
		this.name = name;
		this.shape = shape;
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

	public boolean contains(double px, double py) {
		double wx = worldX(), wy = worldY();
		return px >= wx && py >= wy && px < wx + boundsWidth() && py < wy + boundsHeight();
	}

	public boolean overlaps(Entity other) {
		return Collision.rectangles(worldX(), worldY(), boundsWidth(), boundsHeight(),
				other.worldX(), other.worldY(), other.boundsWidth(), other.boundsHeight());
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
		new ArrayList<>(children).forEach(Entity::start);
	}

	public void update(long delta) {
		new ArrayList<>(behaviours).forEach(b -> b.update(delta));
		new ArrayList<>(children).forEach(c -> c.update(delta));
	}

	public void render(Renderer renderer) {
		if (!visible) {
			return;
		}
		int wx = (int) Math.floor(worldX());
		int wy = (int) Math.floor(worldY());
		switch (shape) {
		case CIRCLE:
			int radius = Math.min(width, height) / 2;
			renderer.fillCircle(wx + width / 2, wy + height / 2, radius, color);
			break;
		case TEXT:
			renderer.text(text, wx, wy, color, textScale);
			break;
		default:
			renderer.fillRec(wx, wy, width, height, color);
		}
		for (Behaviour behaviour : new ArrayList<>(behaviours)) {
			behaviour.render(renderer);
		}
		for (Entity child : new ArrayList<>(children)) {
			child.render(renderer);
		}
	}

	/** A deep copy of this entity and its children, without parent or behaviours. */
	public Entity copy() {
		Entity copy = new Entity(name, shape);
		copy.x = x;
		copy.y = y;
		copy.width = width;
		copy.height = height;
		copy.color = color;
		copy.text = text;
		copy.textScale = textScale;
		copy.visible = visible;
		copy.script = script;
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

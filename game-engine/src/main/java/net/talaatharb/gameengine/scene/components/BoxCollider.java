package net.talaatharb.gameengine.scene.components;

import java.util.List;

import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.physics.Collision;
import net.talaatharb.gameengine.physics.Motion.Rect;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.Entity;

/**
 * An axis-aligned collision box. A width or height of 0 uses the entity's
 * drawn bounds. Solid colliders block {@link RigidBody} movement; triggers
 * report {@code onTriggerEnter}/{@code onTriggerExit} to scripts instead.
 */
@Getter
@Setter
public class BoxCollider extends Component {
	private int offsetX;
	private int offsetY;
	private int width;
	private int height;
	private boolean trigger;

	@Override
	public List<ComponentProperty> properties() {
		return List.of(
				ComponentProperty.integer("offsetX", this::getOffsetX, this::setOffsetX, -4096, 4096),
				ComponentProperty.integer("offsetY", this::getOffsetY, this::setOffsetY, -4096, 4096),
				ComponentProperty.integer("width", this::getWidth, this::setWidth, 0, 4096),
				ComponentProperty.integer("height", this::getHeight, this::setHeight, 0, 4096),
				ComponentProperty.bool("trigger", this::isTrigger, this::setTrigger));
	}

	/** The box relative to the entity, or null when it has no area. */
	public Rect localRect() {
		double x = offsetX, y = offsetY, w = width, h = height;
		if (width <= 0 || height <= 0) {
			Rect auto = getEntity() == null ? null : getEntity().localBounds();
			if (auto == null) {
				return null;
			}
			x += auto.x();
			y += auto.y();
			w = width > 0 ? width : auto.width();
			h = height > 0 ? height : auto.height();
		}
		return w > 0 && h > 0 ? new Rect(x, y, w, h) : null;
	}

	/** The box in world coordinates, or null. */
	public Rect worldRect() {
		Rect local = localRect();
		Entity entity = getEntity();
		return local == null ? null
				: new Rect(entity.worldX() + local.x(), entity.worldY() + local.y(), local.width(), local.height());
	}

	public boolean overlaps(BoxCollider other) {
		Rect a = worldRect(), b = other.worldRect();
		return a != null && b != null
				&& Collision.rectangles(a.x(), a.y(), a.width(), a.height(), b.x(), b.y(), b.width(), b.height());
	}
}

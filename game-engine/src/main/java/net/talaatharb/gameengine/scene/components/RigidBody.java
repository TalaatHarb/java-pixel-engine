package net.talaatharb.gameengine.scene.components;

import java.util.ArrayList;
import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.physics.Motion;
import net.talaatharb.gameengine.physics.Motion.Rect;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;

/**
 * Moves the entity by its velocity and gravity (pixels per second), stopping
 * at solid {@link BoxCollider}s of other entities. The body uses its own solid
 * collider; without one it moves freely.
 */
@Getter
@Setter
public class RigidBody extends Component {
	private double velocityX;
	private double velocityY;
	private double gravity;

	@Setter(AccessLevel.NONE)
	private boolean grounded;
	@Setter(AccessLevel.NONE)
	private boolean blockedX;
	@Setter(AccessLevel.NONE)
	private boolean blockedY;

	@Override
	public List<ComponentProperty> properties() {
		return List.of(
				ComponentProperty.decimal("velocityX", this::getVelocityX, this::setVelocityX),
				ComponentProperty.decimal("velocityY", this::getVelocityY, this::setVelocityY),
				ComponentProperty.decimal("gravity", this::getGravity, this::setGravity));
	}

	@Override
	public List<String> requiredTypes() {
		return List.of("BoxCollider");
	}

	@Override
	public void update(long delta) {
		double seconds = delta / 1_000_000_000.0;
		velocityY += gravity * seconds;
		Entity entity = getEntity();
		BoxCollider body = solidCollider(entity);
		List<Rect> obstacles = obstacles(entity);

		double dx = velocityX * seconds;
		Rect rect = body == null ? null : body.worldRect();
		double movedX = rect == null ? dx : Motion.moveX(rect, dx, obstacles);
		entity.setX(entity.getX() + movedX);
		blockedX = Math.abs(movedX - dx) > 1e-9;
		if (blockedX) {
			velocityX = 0;
		}

		double dy = velocityY * seconds;
		rect = body == null ? null : body.worldRect();
		double movedY = rect == null ? dy : Motion.moveY(rect, dy, obstacles);
		entity.setY(entity.getY() + movedY);
		blockedY = Math.abs(movedY - dy) > 1e-9;
		grounded = blockedY && dy > 0;
		if (blockedY) {
			velocityY = 0;
		}
	}

	private static BoxCollider solidCollider(Entity entity) {
		for (BoxCollider collider : entity.getComponents(BoxCollider.class)) {
			if (collider.isEnabled() && !collider.isTrigger()) {
				return collider;
			}
		}
		return null;
	}

	private static List<Rect> obstacles(Entity self) {
		List<Rect> result = new ArrayList<>();
		Scene scene = self.getScene();
		if (scene == null) {
			return result;
		}
		for (Entity other : scene.all()) {
			if (other == self || !other.isVisibleInHierarchy()) {
				continue;
			}
			for (BoxCollider collider : other.getComponents(BoxCollider.class)) {
				Rect rect = collider.isEnabled() && !collider.isTrigger() ? collider.worldRect() : null;
				if (rect != null) {
					result.add(rect);
				}
			}
		}
		return result;
	}
}

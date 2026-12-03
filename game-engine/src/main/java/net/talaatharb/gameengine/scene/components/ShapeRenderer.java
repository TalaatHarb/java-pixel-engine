package net.talaatharb.gameengine.scene.components;

import java.util.List;

import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.physics.Motion.Rect;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.Entity;

/** Draws a filled rectangle or circle relative to the entity. */
@Getter
@Setter
public class ShapeRenderer extends Component {
	public static final List<String> SHAPES = List.of("RECTANGLE", "CIRCLE");

	private String shape = "RECTANGLE";
	private int offsetX;
	private int offsetY;
	private int width = 16;
	private int height = 16;
	private int color = 0xffffff;

	@Override
	public List<ComponentProperty> properties() {
		return List.of(
				ComponentProperty.choice("shape", SHAPES, this::getShape, this::setShape),
				ComponentProperty.integer("offsetX", this::getOffsetX, this::setOffsetX, -4096, 4096),
				ComponentProperty.integer("offsetY", this::getOffsetY, this::setOffsetY, -4096, 4096),
				ComponentProperty.integer("width", this::getWidth, this::setWidth, 1, 4096),
				ComponentProperty.integer("height", this::getHeight, this::setHeight, 1, 4096),
				ComponentProperty.color("color", this::getColor, this::setColor));
	}

	@Override
	public Rect bounds() {
		return width > 0 && height > 0 ? new Rect(offsetX, offsetY, width, height) : null;
	}

	@Override
	public void render(Renderer renderer) {
		Entity entity = getEntity();
		int x = (int) Math.floor(entity.worldX()) + offsetX;
		int y = (int) Math.floor(entity.worldY()) + offsetY;
		if ("CIRCLE".equals(shape)) {
			renderer.fillCircle(x + width / 2, y + height / 2, Math.min(width, height) / 2, color);
		} else {
			renderer.fillRec(x, y, width, height, color);
		}
	}
}

package net.talaatharb.gameengine.scene.components;

import java.util.List;

import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.physics.Motion.Rect;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.ComponentProperty.Kind;
import net.talaatharb.gameengine.scene.Entity;

/** Draws pixel-font text relative to the entity, e.g. a label above a character. */
@Getter
@Setter
public class TextRenderer extends Component {
	private String text = "Text";
	private int offsetX;
	private int offsetY;
	private int color = 0xffffff;
	private int scale = 1;

	@Override
	public List<ComponentProperty> properties() {
		return List.of(
				ComponentProperty.string("text", Kind.TEXT, this::getText, this::setText),
				ComponentProperty.integer("offsetX", this::getOffsetX, this::setOffsetX, -4096, 4096),
				ComponentProperty.integer("offsetY", this::getOffsetY, this::setOffsetY, -4096, 4096),
				ComponentProperty.color("color", this::getColor, this::setColor),
				ComponentProperty.integer("scale", this::getScale, this::setScale, 1, 16));
	}

	public void setText(String text) {
		this.text = text == null ? "" : text;
	}

	@Override
	public Rect bounds() {
		int w = Renderer.textWidth(text, scale);
		int lines = text.isEmpty() ? 0 : (int) text.chars().filter(c -> c == '\n').count() + 1;
		int h = lines == 0 ? 0 : (lines * 8 - 1) * scale;
		return w > 0 && h > 0 ? new Rect(offsetX, offsetY, w, h) : null;
	}

	@Override
	public void render(Renderer renderer) {
		Entity entity = getEntity();
		renderer.text(text, (int) Math.floor(entity.worldX()) + offsetX, (int) Math.floor(entity.worldY()) + offsetY,
				color, scale);
	}
}

package net.talaatharb.gameengine.scene.components;

import java.util.List;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.AssetManager;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.graphics.Sprite;
import net.talaatharb.gameengine.graphics.SpriteSheet;
import net.talaatharb.gameengine.physics.Motion.Rect;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.ComponentProperty.Kind;
import net.talaatharb.gameengine.scene.Entity;

/**
 * Draws one cell of a sprite sheet image. The image is a scene path loaded
 * through the scene's {@link AssetManager}; cells are numbered row by row from
 * the top left. A {@link SpriteAnimator} or script can override the drawn
 * sprite at runtime with {@link #setSprite(Sprite)}. A missing image is drawn
 * as a magenta outline.
 */
@Getter
@Setter
public class SpriteRenderer extends Component {
	private static final int MISSING = 0xff00ff;

	private String image = "";
	private int cellWidth = 16;
	private int cellHeight = 16;
	private int frame;
	private int offsetX;
	private int offsetY;
	private boolean flipX;
	private boolean flipY;
	private int scale = 1;

	/** Runtime override of the drawn sprite, e.g. an animation frame; not saved. */
	@Getter(AccessLevel.NONE)
	private Sprite sprite;

	@Override
	public List<ComponentProperty> properties() {
		return List.of(
				ComponentProperty.string("image", Kind.IMAGE, this::getImage, this::setImage),
				ComponentProperty.integer("cellWidth", this::getCellWidth, this::setCellWidth, 1, 4096),
				ComponentProperty.integer("cellHeight", this::getCellHeight, this::setCellHeight, 1, 4096),
				ComponentProperty.integer("frame", this::getFrame, this::setFrame, 0, 1 << 20),
				ComponentProperty.integer("offsetX", this::getOffsetX, this::setOffsetX, -4096, 4096),
				ComponentProperty.integer("offsetY", this::getOffsetY, this::setOffsetY, -4096, 4096),
				ComponentProperty.bool("flipX", this::isFlipX, this::setFlipX),
				ComponentProperty.bool("flipY", this::isFlipY, this::setFlipY),
				ComponentProperty.integer("scale", this::getScale, this::setScale, 1, 16));
	}

	public void setImage(String image) {
		this.image = image == null ? "" : image;
	}

	/** The image split into cells, or null when there is no image or it cannot be loaded. */
	public SpriteSheet sheet() {
		AssetManager assets = assets();
		return assets == null || image.isBlank() ? null : assets.sheet(image, cellWidth, cellHeight);
	}

	/** The runtime sprite if set, else the {@link #getFrame() frame} cell, else null. */
	public Sprite getSprite() {
		if (sprite != null) {
			return sprite;
		}
		SpriteSheet sheet = sheet();
		return sheet == null || frame >= sheet.cellCount() ? null : sheet.sprite(frame);
	}

	@Override
	public Rect bounds() {
		Sprite current = getSprite();
		int w = current == null ? cellWidth : current.getWidth();
		int h = current == null ? cellHeight : current.getHeight();
		return new Rect(offsetX, offsetY, w * scale, h * scale);
	}

	@Override
	public void render(Renderer renderer) {
		Entity entity = getEntity();
		int x = (int) Math.floor(entity.worldX()) + offsetX;
		int y = (int) Math.floor(entity.worldY()) + offsetY;
		Sprite current = getSprite();
		if (current != null) {
			renderer.sprite(current, x, y, scale, flipX, flipY);
		} else if (!image.isBlank()) {
			int w = cellWidth * scale, h = cellHeight * scale;
			renderer.fillRec(x, y, w, 1, MISSING);
			renderer.fillRec(x, y + h - 1, w, 1, MISSING);
			renderer.fillRec(x, y, 1, h, MISSING);
			renderer.fillRec(x + w - 1, y, 1, h, MISSING);
		}
	}
}

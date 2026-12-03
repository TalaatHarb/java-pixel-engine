package net.talaatharb.gameengine.graphics;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;

import javax.imageio.ImageIO;

/** Loads sprite sheet images (PNG, GIF, BMP, JPEG) as ARGB pixels using ImageIO. */
public class AWTSpriteSheetLoader implements SpriteSheetLoader {

	@Override
	public void load(final SpriteSheet spriteSheet) throws IOException {
		final String path = spriteSheet.getPath();
		final BufferedImage image;
		if (spriteSheet.isExternal()) {
			image = ImageIO.read(new File(path));
		} else {
			final URL resource = Thread.currentThread().getContextClassLoader().getResource(path);
			if (resource == null) {
				throw new IOException("Sprite sheet resource not found: " + path);
			}
			image = ImageIO.read(resource);
		}
		if (image == null) {
			throw new IOException("Unsupported image format: " + path);
		}
		final int w = image.getWidth();
		final int h = image.getHeight();
		final int[] pixels = new int[w * h];
		image.getRGB(0, 0, w, h, pixels, 0, w);
		spriteSheet.setWidth(w);
		spriteSheet.setHeight(h);
		spriteSheet.setPixels(pixels);
	}
}

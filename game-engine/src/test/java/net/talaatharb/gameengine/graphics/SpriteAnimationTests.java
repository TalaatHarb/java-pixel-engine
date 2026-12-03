package net.talaatharb.gameengine.graphics;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import net.talaatharb.gameengine.graphics.Animation.Mode;
import net.talaatharb.gameengine.scene.Entity;

class SpriteAnimationTests {
	private static final int RED = 0xffff0000, CLEAR = 0x00000000;

	private static class TestRenderer extends Renderer {
		TestRenderer(int width, int height) {
			super(width, height);
			pixels = new int[width * height];
		}
		int pixel(int x, int y) { return pixels[y * width + x]; }
	}

	/** A 3x2-cell sheet of 2x1 cells where every pixel of cell n has the value 0xff000000 | n. */
	private static SpriteSheet numberedSheet() {
		int[] pixels = new int[6 * 2];
		for (int y = 0; y < 2; y++)
			for (int x = 0; x < 6; x++)
				pixels[y * 6 + x] = 0xff000000 | (y * 3 + x / 2);
		return new SpriteSheet(6, 2, pixels, 2, 1);
	}

	private static List<Sprite> frames(int count) {
		return numberedSheet().sprites(0, count);
	}

	@Test
	void sheetAddressesRectangularCellsByPositionIndexAndRegion() {
		SpriteSheet sheet = numberedSheet();
		assertEquals(3, sheet.getCellsX());
		assertEquals(2, sheet.getCellsY());
		assertEquals(6, sheet.cellCount());
		assertEquals(0xff000004, sheet.sprite(1, 1).pixel(1, 0));
		assertEquals(0xff000005, sheet.sprite(5).pixel(0, 0));
		Sprite wide = sheet.sprite(1, 0, 2, 2);
		assertEquals(4, wide.getWidth());
		assertEquals(2, wide.getHeight());
		assertEquals(0xff000005, wide.pixel(3, 1));
		assertEquals(List.of(0xff000003, 0xff000004, 0xff000005),
				sheet.row(1).stream().map(s -> s.pixel(0, 0)).toList());
		assertEquals(0xff000001, sheet.region(3, 0, 2, 2).pixel(0, 0));
		assertThrows(IndexOutOfBoundsException.class, () -> sheet.sprite(6));
		assertThrows(IndexOutOfBoundsException.class, () -> sheet.sprite(2, 0, 2, 1));
		assertThrows(IndexOutOfBoundsException.class, () -> sheet.region(5, 0, 2, 1));
	}

	@Test
	void drawsSpritesWithTransparencyBlendingScaleFlipAndClipping() {
		Sprite sprite = new Sprite(2, 1, new int[] { RED, CLEAR });
		TestRenderer renderer = new TestRenderer(4, 2);
		renderer.fillRec(0, 0, 4, 2, 0x0000ff);
		renderer.sprite(sprite, 0, 0);
		assertEquals(0xff0000, renderer.pixel(0, 0));
		assertEquals(0x0000ff, renderer.pixel(1, 0));

		renderer.fillRec(0, 0, 4, 2, 0x0000ff);
		renderer.sprite(sprite, 0, 0, 2, true, false);
		assertEquals(0x0000ff, renderer.pixel(1, 1));
		assertEquals(0xff0000, renderer.pixel(2, 0));
		assertEquals(0xff0000, renderer.pixel(3, 1));

		renderer.fillRec(0, 0, 4, 2, 0x000000);
		renderer.sprite(new Sprite(1, 1, new int[] { 0x80ffffff }), 0, 0);
		assertEquals(0x808080, renderer.pixel(0, 0));

		renderer.sprite(sprite, -1, -1, 2, false, false);
		assertEquals(0x000000, renderer.pixel(1, 0)); // the transparent half lands here
		assertEquals(0xff0000, renderer.pixel(0, 0));

		Sprite keyed = new Sprite(2, 1, new int[] { 0xffff00ff, RED }).withColorKey(0xff00ff);
		assertEquals(0, keyed.pixel(0, 0) >>> 24);
		assertEquals(RED, keyed.pixel(1, 0));
	}

	@Test
	void animationModesPickFramesFromElapsedTime() {
		Animation loop = new Animation(frames(3), 10, Mode.LOOP);
		assertEquals(List.of(0, 0, 1, 2, 0, 1), indices(loop, 0, 9, 10, 25, 30, 41));

		Animation once = new Animation(frames(3), 10, Mode.ONCE);
		assertEquals(List.of(0, 2, 2), indices(once, 0, 25, 1000));
		assertFalse(once.isFinishedAt(29));
		assertTrue(once.isFinishedAt(30));

		Animation pingPong = new Animation(frames(3), 10, Mode.PING_PONG);
		assertEquals(40, pingPong.cycleDuration());
		assertEquals(List.of(0, 1, 2, 1, 0, 1), indices(pingPong, 0, 10, 20, 30, 40, 50));

		Animation varied = new Animation(frames(2), new long[] { 5, 20 }, Mode.LOOP);
		assertEquals(List.of(0, 1, 1, 0), indices(varied, 4, 5, 24, 25));
		assertEquals(100_000_000L, Animation.fps(10, frames(1)).frameDuration(0));
		assertThrows(IllegalArgumentException.class, () -> new Animation(frames(2), new long[] { 5 }, Mode.LOOP));
		assertThrows(IllegalArgumentException.class, () -> new Animation(frames(1), 0, Mode.LOOP));
	}

	private static List<Integer> indices(Animation animation, long... times) {
		return java.util.Arrays.stream(times).mapToObj(t -> animation.frameIndexAt(t)).toList();
	}

	@Test
	void animatorSwitchesStatesAndReportsFinishOnce() {
		Animator animator = new Animator()
				.add("idle", new Animation(frames(2), 10, Mode.LOOP))
				.add("attack", new Animation(frames(3), 10, Mode.ONCE));
		assertEquals("idle", animator.getCurrentName());
		animator.update(15);
		assertEquals(1, animator.getFrameIndex());
		animator.play("idle");
		assertEquals(1, animator.getFrameIndex(), "replaying the current state keeps progress");

		AtomicInteger finished = new AtomicInteger();
		animator.setOnFinished(finished::incrementAndGet);
		animator.play("attack");
		assertEquals(0, animator.getFrameIndex());
		animator.setSpeed(2);
		animator.update(10);
		assertEquals(2, animator.getFrameIndex());
		animator.pause();
		animator.update(100);
		assertFalse(animator.isFinished());
		animator.resume();
		animator.update(100);
		animator.update(100);
		assertTrue(animator.isFinished());
		assertEquals(1, finished.get());
		assertEquals(0xff000002, animator.getFrame().pixel(0, 0));
		assertThrows(IllegalArgumentException.class, () -> animator.play("missing"));
	}

	@Test
	void entityDrawsAnimatedFrameInsteadOfShapeAndCopiesPlayback() {
		Sprite red = new Sprite(1, 1, new int[] { RED });
		Sprite green = new Sprite(1, 1, new int[] { 0xff00ff00 });
		Entity entity = new Entity();
		entity.setX(1);
		entity.setColor(0x0000ff);
		entity.setAnimator(new Animator(new Animation(List.of(red, green), 10, Mode.LOOP)));
		TestRenderer renderer = new TestRenderer(3, 1);
		entity.render(renderer);
		assertEquals(0xff0000, renderer.pixel(1, 0));
		assertEquals(0, renderer.pixel(2, 0), "the shape is not drawn under the sprite");

		Entity copy = entity.copy();
		entity.update(10);
		entity.render(renderer);
		assertEquals(0x00ff00, renderer.pixel(1, 0));
		copy.render(renderer);
		assertEquals(0xff0000, renderer.pixel(1, 0), "copies animate independently");
	}
}

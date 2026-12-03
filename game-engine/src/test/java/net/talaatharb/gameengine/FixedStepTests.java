package net.talaatharb.gameengine;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import net.talaatharb.gameengine.graphics.Renderer;

class FixedStepTests {
	@Test
	void updatesUseFixedNanosecondsAndCanStopFromGameThread() throws Exception {
		CountDownLatch finished = new CountDownLatch(1);
		AtomicLong delta = new AtomicLong();
		Game game = new Game() {
			@Override public void setup() { }
			@Override public void render(Renderer renderer) { }
			@Override protected void renderGame() { }
			@Override public void update(long elapsed) { delta.set(elapsed); stop(); }
			@Override protected void onStop() { finished.countDown(); }
		};
		game.start();
		assertTrue(finished.await(2, TimeUnit.SECONDS));
		assertEquals(1_000_000_000L / 60, delta.get());
		assertFalse(game.isRunning());
	}
}

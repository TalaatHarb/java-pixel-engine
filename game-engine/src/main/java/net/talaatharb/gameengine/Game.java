package net.talaatharb.gameengine;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.talaatharb.gameengine.graphics.Renderable;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.graphics.SpriteSheetLoader;
import net.talaatharb.gameengine.input.Input;
import net.talaatharb.gameengine.logic.Updateable;

@Slf4j
public abstract class Game implements Runnable, Updateable, Renderable {

	public static final int DEFAULT_HEIGHT = 360;

	public static final int DEFAULT_SCALE = 1;

	public static final String DEFAULT_TITLE = "Game";

	public static final int DEFAULT_WIDTH = 640;

	@Getter
	protected int height;

	@Getter
	protected Input input;

	protected Renderer renderer;

	@Getter
	protected volatile boolean running = true;

	@Getter
	protected int scale;

	@Getter
	protected SpriteSheetLoader spriteSheetLoader;

	protected Thread thread;

	protected String title;

	@Getter
	protected int width;

	public Game() {
		this(DEFAULT_HEIGHT, DEFAULT_WIDTH, DEFAULT_SCALE, DEFAULT_TITLE);
	}

	public Game(final int height, final int width, final int scale,
			final String title) {
		this.height = height;
		this.scale = scale;
		this.title = title;
		this.width = width;

		log.debug("Constructing game: " + this.title);
		log.debug(String.format("Width: %d, Height: %d, Scale: %d", this.width,
				this.height, this.scale));
	}

	public Game(final int height, final int width, final String title) {
		this(height, width, DEFAULT_SCALE, title);
	}

	protected abstract void renderGame();

	public void run() {
		log.debug("Game starting");

		try {
			setup();

			final long updateTime = 1_000_000_000L / 60;
			long lastTime = System.nanoTime();
			long deltaUpdate = 0;
			while (running) {
				long now = System.nanoTime();
				// Limit catch-up after a pause so the game remains responsive.
				deltaUpdate = Math.min(deltaUpdate + now - lastTime, updateTime * 5);
				while (running && deltaUpdate >= updateTime) {
					update(updateTime);
					deltaUpdate -= updateTime;
				}

				if (!running) break;
				renderGame();
				lastTime = now;
				long remaining = updateTime - (System.nanoTime() - now);
				if (remaining > 0) java.util.concurrent.locks.LockSupport.parkNanos(remaining);
			}
		} finally {
			running = false;
			try {
				if (input != null) input.release();
			} finally {
				onStop();
			}
		}
	}

	public abstract void setup();

	protected void onStop() {
	}

	public synchronized void start() {
		if (thread != null) {
			throw new IllegalStateException("Game has already been started");
		}
		if (!running) {
			throw new IllegalStateException("Game has been stopped");
		}
		thread = new Thread(this, title);
		thread.start();
	}

	public void stop() {
		running = false;
	}
}

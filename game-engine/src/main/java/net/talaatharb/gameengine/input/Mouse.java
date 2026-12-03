package net.talaatharb.gameengine.input;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class Mouse {

	private static final int MAX_PENDING_PRESSES = 1024;
	public static final int LEFT = 1;
	public static final int MIDDLE = 2;
	public static final int RIGHT = 3;

	public record Press(int button, int x, int y) {
	}

	protected int button = -1;
	protected final int scale;
	protected int x;
	protected int y;

	private final Set<Integer> buttons = new HashSet<>();
	private final Deque<Press> presses = new ArrayDeque<>();
	private boolean overflowLogged;

	public Mouse(final int scale) {
		if (scale <= 0) throw new IllegalArgumentException("scale must be positive");
		this.scale = scale;
	}

	public synchronized int getX() {
		return Math.floorDiv(x, scale);
	}

	public synchronized int getY() {
		return Math.floorDiv(y, scale);
	}

	/** Most recently pressed button, another held button, or -1 if none is held. */
	public synchronized int getButton() {
		return button;
	}

	public synchronized boolean isButtonPressed(int button) {
		return buttons.contains(button);
	}

	/**
	 * Removes the next press and its position. The queue retains up to 1024
	 * presses, discarding the oldest and logging a warning if it overflows.
	 */
	public synchronized Press pollPress() {
		Press press = presses.pollFirst();
		if (presses.size() < MAX_PENDING_PRESSES) overflowLogged = false;
		return press;
	}

	protected synchronized void setPosition(int x, int y) {
		this.x = x;
		this.y = y;
	}

	protected synchronized void pressButton(int button, int x, int y) {
		if (button <= 0) return;
		setPosition(x, y);
		if (buttons.add(button)) {
			this.button = button;
			if (presses.size() == MAX_PENDING_PRESSES) {
				presses.removeFirst();
				if (!overflowLogged) {
					log.warn("Mouse press queue full; dropping oldest presses");
					overflowLogged = true;
				}
			}
			presses.addLast(new Press(button, getX(), getY()));
		}
	}

	protected synchronized void releaseButton(int button, int x, int y) {
		setPosition(x, y);
		buttons.remove(button);
		if (this.button == button) {
			this.button = buttons.isEmpty() ? -1 : buttons.iterator().next();
		}
	}

	protected synchronized void clearButtons() {
		buttons.clear();
		button = -1;
	}

	protected synchronized void clearPresses() {
		presses.clear();
		overflowLogged = false;
	}

	public abstract void release();
}

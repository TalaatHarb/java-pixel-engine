package net.talaatharb.gameengine.graphics;

import java.util.Arrays;
import java.util.List;

/**
 * An immutable sequence of sprite frames with per-frame durations in
 * nanoseconds. Frame lookup is a pure function of elapsed time; use
 * {@link Animator} to keep playback state.
 */
public final class Animation {

	public enum Mode {
		/** Repeats from the first frame after the last. */
		LOOP,
		/** Plays once and holds the last frame. */
		ONCE,
		/** Plays forward then backward (0,1,2,1,0,1,...) without repeating the end frames. */
		PING_PONG
	}

	private final Sprite[] frames;
	private final long[] durations;
	private final Mode mode;
	private final long forwardDuration;
	private final long cycleDuration;

	public Animation(final List<Sprite> frames, final long[] durations, final Mode mode) {
		if (frames.isEmpty() || frames.size() != durations.length) {
			throw new IllegalArgumentException("An animation needs one duration per frame and at least one frame");
		}
		this.frames = frames.toArray(new Sprite[0]);
		this.durations = durations.clone();
		this.mode = java.util.Objects.requireNonNull(mode, "mode");
		long total = 0;
		for (int i = 0; i < this.frames.length; i++) {
			java.util.Objects.requireNonNull(this.frames[i], "frame " + i);
			if (this.durations[i] <= 0) {
				throw new IllegalArgumentException("Frame durations must be positive");
			}
			total += this.durations[i];
		}
		this.forwardDuration = total;
		long back = 0;
		if (mode == Mode.PING_PONG) {
			for (int i = 1; i < this.frames.length - 1; i++) {
				back += this.durations[i];
			}
		}
		this.cycleDuration = total + back;
	}

	/** Every frame shown for frameDuration nanoseconds. */
	public Animation(final List<Sprite> frames, final long frameDuration, final Mode mode) {
		this(frames, filled(frames.size(), frameDuration), mode);
	}

	/** A looping animation at the given frames per second. */
	public static Animation fps(final double fps, final List<Sprite> frames) {
		return fps(fps, Mode.LOOP, frames);
	}

	public static Animation fps(final double fps, final Mode mode, final List<Sprite> frames) {
		if (!(fps > 0)) throw new IllegalArgumentException("fps must be positive");
		return new Animation(frames, Math.max(1L, Math.round(1_000_000_000.0 / fps)), mode);
	}

	public static Animation fps(final double fps, final Mode mode, final Sprite... frames) {
		return fps(fps, mode, Arrays.asList(frames));
	}

	private static long[] filled(final int count, final long duration) {
		final long[] result = new long[count];
		Arrays.fill(result, duration);
		return result;
	}

	public Mode getMode() {
		return mode;
	}

	public int frameCount() {
		return frames.length;
	}

	public Sprite frame(final int index) {
		return frames[index];
	}

	public long frameDuration(final int index) {
		return durations[index];
	}

	/** Length of one cycle in nanoseconds; for ONCE, the time until the last frame ends. */
	public long cycleDuration() {
		return cycleDuration;
	}

	/** True when a ONCE animation has played all frames by the given time. */
	public boolean isFinishedAt(final long time) {
		return mode == Mode.ONCE && time >= forwardDuration;
	}

	public int frameIndexAt(final long time) {
		if (time <= 0 || frames.length == 1) return 0;
		if (mode == Mode.ONCE && time >= forwardDuration) return frames.length - 1;
		long t = time % cycleDuration;
		if (t < forwardDuration) return forwardIndex(t);
		t -= forwardDuration;
		for (int i = frames.length - 2; i > 0; i--) {
			if (t < durations[i]) return i;
			t -= durations[i];
		}
		return 0;
	}

	private int forwardIndex(long t) {
		for (int i = 0; i < frames.length; i++) {
			if (t < durations[i]) return i;
			t -= durations[i];
		}
		return frames.length - 1;
	}

	public Sprite frameAt(final long time) {
		return frames[frameIndexAt(time)];
	}
}

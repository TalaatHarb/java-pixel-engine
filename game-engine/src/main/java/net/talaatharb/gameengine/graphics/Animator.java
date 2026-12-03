package net.talaatharb.gameengine.graphics;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import net.talaatharb.gameengine.logic.Updateable;

/**
 * Plays {@link Animation}s over time. Animations can be registered by name so
 * game code can switch states with {@code play("walk")}; playing the current
 * animation again keeps its progress unless {@link #restart()} is called.
 */
public class Animator implements Updateable {

	private final Map<String, Animation> animations = new LinkedHashMap<>();
	private Animation current;
	private String currentName;
	private long time;
	private double speed = 1;
	private boolean paused;
	private boolean finishNotified;
	private Runnable onFinished;

	public Animator() {
	}

	/** An animator that immediately plays the given animation. */
	public Animator(final Animation animation) {
		play(animation);
	}

	/** Registers an animation under a name; the first one added starts playing. */
	public Animator add(final String name, final Animation animation) {
		animations.put(java.util.Objects.requireNonNull(name, "name"),
				java.util.Objects.requireNonNull(animation, "animation"));
		if (current == null) {
			play(name);
		}
		return this;
	}

	public Animation get(final String name) {
		return animations.get(name);
	}

	public Set<String> names() {
		return Collections.unmodifiableSet(animations.keySet());
	}

	/** Switches to a registered animation; does nothing if it is already playing. */
	public void play(final String name) {
		final Animation animation = animations.get(name);
		if (animation == null) {
			throw new IllegalArgumentException("Unknown animation: " + name);
		}
		if (!name.equals(currentName) || current != animation) {
			start(animation, name);
		}
	}

	/** Plays an animation from its first frame. */
	public void play(final Animation animation) {
		start(java.util.Objects.requireNonNull(animation, "animation"), null);
	}

	private void start(final Animation animation, final String name) {
		current = animation;
		currentName = name;
		restart();
	}

	public void restart() {
		time = 0;
		finishNotified = false;
	}

	@Override
	public void update(final long delta) {
		if (current == null || paused || delta <= 0) return;
		time += Math.round(delta * speed);
		if (current.getMode() == Animation.Mode.ONCE) {
			time = Math.min(time, current.cycleDuration());
			if (current.isFinishedAt(time) && !finishNotified) {
				finishNotified = true;
				if (onFinished != null) onFinished.run();
			}
		} else {
			time %= current.cycleDuration();
		}
	}

	/** The sprite to draw now, or null when nothing is playing. */
	public Sprite getFrame() {
		return current == null ? null : current.frameAt(time);
	}

	public int getFrameIndex() {
		return current == null ? 0 : current.frameIndexAt(time);
	}

	/** True once a ONCE animation has shown its last frame for its full duration. */
	public boolean isFinished() {
		return current != null && current.isFinishedAt(time);
	}

	public Animation getCurrent() {
		return current;
	}

	/** Name of the playing animation, or null if it was played without a name. */
	public String getCurrentName() {
		return currentName;
	}

	/** Elapsed nanoseconds in the current animation (within the cycle for looping modes). */
	public long getTime() {
		return time;
	}

	public void setTime(final long time) {
		this.time = Math.max(0, time);
		finishNotified = current != null && current.isFinishedAt(this.time);
		if (current != null && current.getMode() != Animation.Mode.ONCE) {
			this.time %= current.cycleDuration();
		}
	}

	public double getSpeed() {
		return speed;
	}

	/** Playback rate multiplier; 1 is normal speed and 0 freezes the animation. */
	public void setSpeed(final double speed) {
		if (!(speed >= 0) || Double.isInfinite(speed)) {
			throw new IllegalArgumentException("speed must be zero or positive");
		}
		this.speed = speed;
	}

	public boolean isPaused() {
		return paused;
	}

	public void pause() {
		paused = true;
	}

	public void resume() {
		paused = false;
	}

	/** Called once each time a ONCE animation finishes. */
	public void setOnFinished(final Runnable onFinished) {
		this.onFinished = onFinished;
	}

	/** An independent animator sharing this one's animations and playback position. */
	public Animator copy() {
		final Animator copy = new Animator();
		copy.animations.putAll(animations);
		copy.current = current;
		copy.currentName = currentName;
		copy.time = time;
		copy.speed = speed;
		copy.paused = paused;
		copy.finishNotified = finishNotified;
		return copy;
	}
}

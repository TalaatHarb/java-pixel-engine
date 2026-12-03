package net.talaatharb.gameengine.scene.components;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.talaatharb.gameengine.graphics.Animation;
import net.talaatharb.gameengine.graphics.Animator;
import net.talaatharb.gameengine.graphics.Sprite;
import net.talaatharb.gameengine.graphics.SpriteSheet;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.ComponentProperty.Kind;

/**
 * Animates the entity's {@link SpriteRenderer} with named clips of sheet
 * cells. Clips are written one per line as
 * {@code name: 0-3,5 @8 loop|once|pingpong}, where the frame list uses
 * row-major cell indexes, {@code @fps} defaults to 8 and the mode to loop.
 * Lines starting with {@code #} are comments. Scripts switch clips with
 * {@code play("walk")}.
 */
@Slf4j
@Getter
@Setter
public class SpriteAnimator extends Component {

	/** A parsed clip definition. */
	public record Clip(String name, List<Integer> frames, double fps, Animation.Mode mode) {
	}

	private String clips = "idle: 0";
	private String initial = "";
	private double speed = 1;
	private boolean autoplay = true;

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private Animator animator;
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private SpriteSheet builtFor;
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private String builtClips;

	@Override
	public List<ComponentProperty> properties() {
		return List.of(
				ComponentProperty.string("clips", Kind.TEXT, this::getClips, this::setClips),
				ComponentProperty.string("initial", Kind.STRING, this::getInitial, this::setInitial),
				ComponentProperty.decimal("speed", this::getSpeed, this::setSpeed),
				ComponentProperty.bool("autoplay", this::isAutoplay, this::setAutoplay));
	}

	@Override
	public List<String> requiredTypes() {
		return List.of("SpriteRenderer");
	}

	public void setClips(String clips) {
		this.clips = clips == null ? "" : clips;
	}

	public void setInitial(String initial) {
		this.initial = initial == null ? "" : initial;
	}

	public void setSpeed(double speed) {
		this.speed = speed;
		if (animator != null) {
			animator.setSpeed(speed);
		}
	}

	/** Parses clip lines; throws IllegalArgumentException with the offending line. */
	public static List<Clip> parseClips(String text) {
		List<Clip> result = new ArrayList<>();
		if (text == null) {
			return result;
		}
		for (String raw : text.split("\\R")) {
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}
			try {
				result.add(parseClip(line));
			} catch (RuntimeException e) {
				throw new IllegalArgumentException("Invalid clip \"" + line + "\": " + e.getMessage(), e);
			}
		}
		return result;
	}

	private static Clip parseClip(String line) {
		int colon = line.indexOf(':');
		if (colon <= 0) {
			throw new IllegalArgumentException("expected name: frames");
		}
		String name = line.substring(0, colon).strip();
		String rest = line.substring(colon + 1).strip();
		double fps = 8;
		Animation.Mode mode = Animation.Mode.LOOP;
		String[] words = rest.split("\\s+");
		StringBuilder frameText = new StringBuilder();
		for (String word : words) {
			if (word.startsWith("@")) {
				fps = Double.parseDouble(word.substring(1));
				if (fps <= 0) {
					throw new IllegalArgumentException("fps must be positive");
				}
			} else if (word.matches("(?i)loop|once|ping-?_?pong")) {
				mode = word.toLowerCase(Locale.ROOT).startsWith("ping") ? Animation.Mode.PING_PONG
						: Animation.Mode.valueOf(word.toUpperCase(Locale.ROOT));
			} else {
				frameText.append(word);
			}
		}
		List<Integer> frames = new ArrayList<>();
		for (String part : frameText.toString().split(",")) {
			if (part.isEmpty()) {
				continue;
			}
			int dash = part.indexOf('-', 1);
			if (dash > 0) {
				int from = Integer.parseInt(part.substring(0, dash));
				int to = Integer.parseInt(part.substring(dash + 1));
				int step = from <= to ? 1 : -1;
				for (int i = from; i != to + step; i += step) {
					frames.add(i);
				}
			} else {
				frames.add(Integer.parseInt(part));
			}
		}
		if (frames.isEmpty() || frames.stream().anyMatch(f -> f < 0)) {
			throw new IllegalArgumentException("expected non-negative frame indexes");
		}
		return new Clip(name, List.copyOf(frames), fps, mode);
	}

	/**
	 * The animator built from the clips and the sibling renderer's sheet, or
	 * null when the sheet is unavailable. Clips referencing missing cells are
	 * skipped.
	 */
	public Animator getAnimator() {
		SpriteRenderer renderer = renderer();
		SpriteSheet sheet = renderer == null ? null : renderer.sheet();
		if (sheet == null) {
			return null;
		}
		if (animator == null || sheet != builtFor || !clips.equals(builtClips)) {
			String previous = animator == null ? null : animator.getCurrentName();
			Animator built = new Animator();
			List<Clip> parsed;
			try {
				parsed = parseClips(clips);
			} catch (IllegalArgumentException e) {
				log.warn("{} on {}: {}", getType(), getEntity(), e.getMessage());
				parsed = List.of();
			}
			for (Clip clip : parsed) {
				if (clip.frames().stream().allMatch(f -> f < sheet.cellCount())) {
					List<Sprite> sprites = new ArrayList<>();
					clip.frames().forEach(f -> sprites.add(sheet.sprite(f)));
					built.add(clip.name(), Animation.fps(clip.fps(), clip.mode(), sprites));
				}
			}
			built.setSpeed(speed);
			String first = previous != null && built.get(previous) != null ? previous : initial;
			if (!first.isBlank() && built.get(first) != null) {
				built.play(first);
			}
			if (!autoplay) {
				built.pause();
			}
			animator = built;
			builtFor = sheet;
			builtClips = clips;
		}
		return animator;
	}

	/** Switches to a named clip, resuming playback; unknown names are ignored. */
	public void play(String name) {
		Animator current = getAnimator();
		if (current != null && current.get(name) != null) {
			current.play(name);
			current.resume();
			showFrame(current);
		}
	}

	/** The name of the playing clip, or null. */
	public String getCurrent() {
		Animator current = getAnimator();
		return current == null ? null : current.getCurrentName();
	}

	private SpriteRenderer renderer() {
		return getEntity() == null ? null : getEntity().getComponent(SpriteRenderer.class);
	}

	@Override
	public void start() {
		Animator current = getAnimator();
		if (current != null) {
			showFrame(current);
		}
	}

	@Override
	public void update(long delta) {
		Animator current = getAnimator();
		if (current != null) {
			current.update(delta);
			showFrame(current);
		}
	}

	private void showFrame(Animator current) {
		SpriteRenderer renderer = renderer();
		if (renderer != null) {
			renderer.setSprite(current.getFrame());
		}
	}
}

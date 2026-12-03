package net.talaatharb.gameengine.scene;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A named, typed value of a component. Properties drive both scene
 * serialization and the editor's inspector, so a component only declares them
 * once. {@link #set} converts JSON-style values (numbers, "#rrggbb" colors,
 * strings) to the property's type.
 */
public final class ComponentProperty {

	public enum Kind {
		INT, DOUBLE, BOOLEAN, STRING,
		/** Multi-line string. */
		TEXT,
		/** RGB integer, stored as "#rrggbb". */
		COLOR,
		/** One of {@link #getChoices()}. */
		CHOICE,
		/** Project-relative image path. */
		IMAGE,
		/** Project-relative script path. */
		SCRIPT
	}

	private final String name;
	private final Kind kind;
	private final Supplier<Object> getter;
	private final Consumer<Object> setter;
	private final List<String> choices;
	private final int min;
	private final int max;

	private ComponentProperty(String name, Kind kind, Supplier<Object> getter, Consumer<Object> setter,
			List<String> choices, int min, int max) {
		this.name = Objects.requireNonNull(name, "name");
		this.kind = kind;
		this.getter = getter;
		this.setter = setter;
		this.choices = choices;
		this.min = min;
		this.max = max;
	}

	public static ComponentProperty integer(String name, Supplier<Integer> getter, Consumer<Integer> setter,
			int min, int max) {
		return new ComponentProperty(name, Kind.INT, getter::get, v -> setter.accept((Integer) v), List.of(),
				min, max);
	}

	public static ComponentProperty decimal(String name, Supplier<Double> getter, Consumer<Double> setter) {
		return new ComponentProperty(name, Kind.DOUBLE, getter::get, v -> setter.accept((Double) v), List.of(),
				0, 0);
	}

	public static ComponentProperty bool(String name, Supplier<Boolean> getter, Consumer<Boolean> setter) {
		return new ComponentProperty(name, Kind.BOOLEAN, getter::get, v -> setter.accept((Boolean) v),
				List.of(), 0, 0);
	}

	/** A STRING, TEXT, IMAGE or SCRIPT property. */
	public static ComponentProperty string(String name, Kind kind, Supplier<String> getter,
			Consumer<String> setter) {
		if (kind != Kind.STRING && kind != Kind.TEXT && kind != Kind.IMAGE && kind != Kind.SCRIPT) {
			throw new IllegalArgumentException("Not a string kind: " + kind);
		}
		return new ComponentProperty(name, kind, getter::get, v -> setter.accept((String) v), List.of(), 0, 0);
	}

	public static ComponentProperty color(String name, Supplier<Integer> getter, Consumer<Integer> setter) {
		return new ComponentProperty(name, Kind.COLOR, getter::get, v -> setter.accept((Integer) v), List.of(),
				0, 0xffffff);
	}

	public static ComponentProperty choice(String name, List<String> choices, Supplier<String> getter,
			Consumer<String> setter) {
		return new ComponentProperty(name, Kind.CHOICE, getter::get, v -> setter.accept((String) v),
				List.copyOf(choices), 0, 0);
	}

	public String getName() {
		return name;
	}

	public Kind getKind() {
		return kind;
	}

	public List<String> getChoices() {
		return choices;
	}

	public int getMin() {
		return min;
	}

	public int getMax() {
		return max;
	}

	public Object get() {
		return getter.get();
	}

	/** Converts and stores a value; integers are clamped to the property's range. */
	public void set(Object value) {
		setter.accept(convert(value));
	}

	private Object convert(Object value) {
		switch (kind) {
		case INT:
			return Math.max(min, Math.min(max, number(value).intValue()));
		case DOUBLE:
			return number(value).doubleValue();
		case BOOLEAN:
			return value instanceof Boolean ? (Boolean) value : Boolean.parseBoolean(String.valueOf(value));
		case COLOR:
			if (value instanceof String && ((String) value).startsWith("#")) {
				return Integer.parseInt(((String) value).substring(1), 16) & 0xffffff;
			}
			return number(value).intValue() & 0xffffff;
		case CHOICE:
			String choice = String.valueOf(value);
			if (!choices.contains(choice)) {
				throw new IllegalArgumentException(name + " must be one of " + choices + ": " + choice);
			}
			return choice;
		default:
			return value == null ? "" : value.toString();
		}
	}

	private Number number(Object value) {
		if (value instanceof Number) {
			return (Number) value;
		}
		try {
			return Double.valueOf(String.valueOf(value).trim());
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException(name + " must be a number: " + value, e);
		}
	}

	/** The value in serializable form: colors become "#rrggbb". */
	public Object toJsonValue() {
		Object value = get();
		return kind == Kind.COLOR ? String.format("#%06x", ((Integer) value) & 0xffffff) : value;
	}
}

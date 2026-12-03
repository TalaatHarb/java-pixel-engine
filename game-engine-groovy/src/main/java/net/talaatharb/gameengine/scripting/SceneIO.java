package net.talaatharb.gameengine.scripting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import groovy.json.JsonOutput;
import groovy.json.JsonSlurper;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.ComponentTypes;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;

/**
 * Reads and writes scenes and prefabs as JSON. Colors are stored as "#rrggbb";
 * components as {type, enabled, ...properties}. A prefab file holds a single
 * entity object, with its components and children.
 */
public final class SceneIO {

	private SceneIO() {
	}

	public static Scene load(Path file) throws IOException {
		return fromJson(Files.readString(file, StandardCharsets.UTF_8));
	}

	public static void save(Scene scene, Path file) throws IOException {
		Files.writeString(file, toJson(scene), StandardCharsets.UTF_8);
	}

	public static String toJson(Scene scene) {
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("name", scene.getName());
		json.put("width", scene.getWidth());
		json.put("height", scene.getHeight());
		json.put("background", color(scene.getBackground()));
		json.put("entities", entities(scene.getEntities()));
		return JsonOutput.prettyPrint(JsonOutput.toJson(json)) + System.lineSeparator();
	}

	public static Scene fromJson(String text) {
		Object parsed = new JsonSlurper().parseText(text);
		if (!(parsed instanceof Map)) {
			throw new IllegalArgumentException("A scene must be a JSON object");
		}
		Map<?, ?> json = (Map<?, ?>) parsed;
		Scene scene = new Scene();
		scene.setName(string(json, "name", scene.getName()));
		scene.setWidth(number(json, "width", scene.getWidth()).intValue());
		scene.setHeight(number(json, "height", scene.getHeight()).intValue());
		scene.setBackground(color(json, "background", scene.getBackground()));
		for (Object child : list(json, "entities")) {
			scene.add(entity((Map<?, ?>) child));
		}
		return scene;
	}

	public static Entity loadPrefab(Path file) throws IOException {
		return prefabFromJson(Files.readString(file, StandardCharsets.UTF_8));
	}

	public static void savePrefab(Entity entity, Path file) throws IOException {
		Files.writeString(file, prefabToJson(entity), StandardCharsets.UTF_8);
	}

	public static String prefabToJson(Entity entity) {
		return JsonOutput.prettyPrint(JsonOutput.toJson(entity(entity))) + System.lineSeparator();
	}

	public static Entity prefabFromJson(String text) {
		Object parsed = new JsonSlurper().parseText(text);
		if (!(parsed instanceof Map)) {
			throw new IllegalArgumentException("A prefab must be a JSON object");
		}
		return entity((Map<?, ?>) parsed);
	}

	private static List<Map<String, Object>> entities(List<Entity> entities) {
		List<Map<String, Object>> result = new ArrayList<>();
		for (Entity entity : entities) {
			result.add(entity(entity));
		}
		return result;
	}

	private static Map<String, Object> entity(Entity entity) {
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("name", entity.getName());
		if (!entity.getTag().isEmpty()) {
			json.put("tag", entity.getTag());
		}
		json.put("shape", entity.getShape().name());
		json.put("x", entity.getX());
		json.put("y", entity.getY());
		json.put("width", entity.getWidth());
		json.put("height", entity.getHeight());
		json.put("color", color(entity.getColor()));
		json.put("visible", entity.isVisible());
		if (entity.getShape() == Shape.TEXT) {
			json.put("text", entity.getText());
			json.put("textScale", entity.getTextScale());
		}
		if (entity.getScript() != null) {
			json.put("script", entity.getScript());
		}
		if (!entity.getComponents().isEmpty()) {
			json.put("components", components(entity));
		}
		json.put("children", entities(entity.getChildren()));
		return json;
	}

	private static List<Map<String, Object>> components(Entity entity) {
		List<Map<String, Object>> result = new ArrayList<>();
		for (Component component : entity.getComponents()) {
			Map<String, Object> json = new LinkedHashMap<>();
			json.put("type", component.getType());
			json.put("enabled", component.isEnabled());
			for (ComponentProperty property : component.properties()) {
				json.put(property.getName(), property.toJsonValue());
			}
			result.add(json);
		}
		return result;
	}

	private static Component component(Map<?, ?> json) {
		String type = string(json, "type", null);
		if (type == null || !ComponentTypes.exists(type)) {
			throw new IllegalArgumentException("Unknown component type: " + type);
		}
		Component component = ComponentTypes.create(type);
		component.setEnabled(!Boolean.FALSE.equals(json.get("enabled")));
		for (ComponentProperty property : component.properties()) {
			if (json.containsKey(property.getName())) {
				property.set(json.get(property.getName()));
			}
		}
		return component;
	}

	private static Entity entity(Map<?, ?> json) {
		Entity entity = new Entity();
		entity.setName(string(json, "name", entity.getName()));
		entity.setTag(string(json, "tag", ""));
		entity.setShape(Shape.valueOf(string(json, "shape", Shape.RECTANGLE.name())));
		entity.setX(number(json, "x", 0).doubleValue());
		entity.setY(number(json, "y", 0).doubleValue());
		entity.setWidth(number(json, "width", entity.getWidth()).intValue());
		entity.setHeight(number(json, "height", entity.getHeight()).intValue());
		entity.setColor(color(json, "color", entity.getColor()));
		entity.setVisible(!Boolean.FALSE.equals(json.get("visible")));
		entity.setText(string(json, "text", ""));
		entity.setTextScale(number(json, "textScale", 1).intValue());
		entity.setScript(string(json, "script", null));
		for (Object component : list(json, "components")) {
			entity.addComponent(component((Map<?, ?>) component));
		}
		for (Object child : list(json, "children")) {
			entity.addChild(entity((Map<?, ?>) child));
		}
		return entity;
	}

	private static String color(int rgb) {
		return String.format("#%06x", rgb & 0xffffff);
	}

	private static int color(Map<?, ?> json, String key, int fallback) {
		Object value = json.get(key);
		if (value instanceof Number) {
			return ((Number) value).intValue();
		}
		if (value instanceof String && ((String) value).startsWith("#")) {
			return Integer.parseInt(((String) value).substring(1), 16);
		}
		return fallback;
	}

	private static String string(Map<?, ?> json, String key, String fallback) {
		Object value = json.get(key);
		return value == null ? fallback : value.toString();
	}

	private static Number number(Map<?, ?> json, String key, Number fallback) {
		Object value = json.get(key);
		return value instanceof Number ? (Number) value : fallback;
	}

	private static List<?> list(Map<?, ?> json, String key) {
		Object value = json.get(key);
		return value instanceof List ? (List<?>) value : List.of();
	}
}

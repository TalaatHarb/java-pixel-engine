package net.talaatharb.gameengine.scene;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import net.talaatharb.gameengine.scene.components.BoxCollider;
import net.talaatharb.gameengine.scene.components.RigidBody;
import net.talaatharb.gameengine.scene.components.ScriptComponent;
import net.talaatharb.gameengine.scene.components.ShapeRenderer;
import net.talaatharb.gameengine.scene.components.SpriteAnimator;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;
import net.talaatharb.gameengine.scene.components.TextRenderer;

/** Registry of component types by name, used to load scenes and list components in the editor. */
public final class ComponentTypes {
	private static final Map<String, Supplier<? extends Component>> TYPES =
			Collections.synchronizedMap(new LinkedHashMap<>());

	static {
		register("ShapeRenderer", ShapeRenderer::new);
		register("TextRenderer", TextRenderer::new);
		register("SpriteRenderer", SpriteRenderer::new);
		register("SpriteAnimator", SpriteAnimator::new);
		register("ScriptComponent", ScriptComponent::new);
		register("BoxCollider", BoxCollider::new);
		register("RigidBody", RigidBody::new);
	}

	private ComponentTypes() {
	}

	/** Registers a custom component; its {@link Component#getType()} must return the same name. */
	public static void register(String type, Supplier<? extends Component> factory) {
		TYPES.put(type, factory);
	}

	/** Registered type names in registration order. */
	public static Set<String> names() {
		synchronized (TYPES) {
			return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(TYPES.keySet()));
		}
	}

	public static boolean exists(String type) {
		return TYPES.containsKey(type);
	}

	public static Component create(String type) {
		Supplier<? extends Component> factory = TYPES.get(type);
		if (factory == null) {
			throw new IllegalArgumentException("Unknown component type: " + type);
		}
		return factory.get();
	}
}

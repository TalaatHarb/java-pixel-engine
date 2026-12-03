package net.talaatharb.gameengine.editor;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import lombok.Getter;
import lombok.Setter;
import net.talaatharb.gameengine.graphics.AWTSpriteSheetLoader;
import net.talaatharb.gameengine.graphics.AssetManager;
import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;
import net.talaatharb.gameengine.scripting.SceneIO;

/** Editor state shared by all panels: the open scene, selection, undo history and play state. */
public class EditorContext {

	/** Change notifications; all are called on the thread that made the change. */
	public interface Listener {
		/** A new scene was opened or the hierarchy changed. */
		default void sceneChanged() {
		}

		default void selectionChanged(Entity selection) {
		}

		/** Entity properties changed; {@code null} means the scene's own properties. */
		default void entityChanged(Entity entity) {
		}

		/** Dirty flag, file or play state changed. */
		default void stateChanged() {
		}

		/** Files were added to or removed from the project. */
		default void filesChanged() {
		}
	}

	private static final int MAX_UNDO = 100;

	private final List<Listener> listeners = new CopyOnWriteArrayList<>();
	private final List<Consumer<String>> logSinks = new CopyOnWriteArrayList<>();
	private final Deque<Snapshot> undo = new ArrayDeque<>();
	private final Deque<Snapshot> redo = new ArrayDeque<>();
	private String lastCheckpointKey;

	@Getter
	private Project project;
	@Getter
	private Scene scene = new Scene();
	@Getter
	private Path scenePath;
	@Getter
	private Entity selection;
	@Getter
	private boolean dirty;
	@Getter
	private boolean playing;

	public EditorContext(Project project) {
		this.project = project;
		this.assets = projectAssets(project);
		scene.setAssets(assets);
	}

	/** Images of the current project, shared by the edited scene and play mode. */
	@Getter
	private AssetManager assets;

	static AssetManager projectAssets(Project project) {
		return new AssetManager(new AWTSpriteSheetLoader(), true, rel -> project.resolve(rel).toString());
	}

	public void addListener(Listener listener) {
		listeners.add(listener);
	}

	public void addLogSink(Consumer<String> sink) {
		logSinks.add(sink);
	}

	public void log(String message) {
		logSinks.forEach(sink -> sink.accept(message));
	}

	/** Set by the editor window to open project scripts in an editor tab. */
	@Setter
	private Consumer<Path> scriptOpener = file -> log("Cannot open " + file);

	public void openScript(String relativePath) {
		scriptOpener.accept(project.resolve(relativePath));
	}

	public void setProject(Project project) {
		this.project = project;
		this.assets = projectAssets(project);
		scene.setAssets(assets);
		fireState();
		filesChanged();
	}

	/** Opens a scene, or a prefab ({@code *.prefab.json}) as a scene holding just its entity. */
	public void openScene(Path file) throws IOException {
		if (Project.isPrefab(file)) {
			Scene prefabScene = new Scene();
			prefabScene.setName(Project.displayName(file).replace(" (prefab)", ""));
			prefabScene.setWidth(scene.getWidth());
			prefabScene.setHeight(scene.getHeight());
			prefabScene.setBackground(scene.getBackground());
			prefabScene.add(SceneIO.loadPrefab(file));
			setScene(prefabScene, file);
		} else {
			setScene(SceneIO.load(file), file);
		}
	}

	/** True when the open document is a prefab rather than a scene. */
	public boolean isEditingPrefab() {
		return scenePath != null && Project.isPrefab(scenePath);
	}

	public void setScene(Scene scene, Path file) {
		this.scene = scene;
		scene.setAssets(assets);
		this.scenePath = file;
		this.selection = null;
		this.dirty = false;
		undo.clear();
		redo.clear();
		lastCheckpointKey = null;
		listeners.forEach(Listener::sceneChanged);
		listeners.forEach(l -> l.selectionChanged(null));
		fireState();
	}

	public void saveScene() throws IOException {
		saveSceneAs(scenePath);
	}

	public void saveSceneAs(Path file) throws IOException {
		if (Project.isPrefab(file)) {
			if (scene.getEntities().size() != 1) {
				throw new IOException("A prefab must have exactly one top-level entity; put the others inside it");
			}
			SceneIO.savePrefab(scene.getEntities().get(0), file);
		} else {
			SceneIO.save(scene, file);
		}
		scenePath = file;
		dirty = false;
		log("Saved " + file.getFileName());
		fireState();
	}

	public String getTitle() {
		String name = scenePath == null ? "untitled" : Project.displayName(scenePath);
		return name + (dirty ? " *" : "");
	}

	public void select(Entity entity) {
		if (entity != null && scene.isRoot(entity)) {
			entity = null;
		}
		if (entity != selection) {
			selection = entity;
			lastCheckpointKey = null;
			Entity selected = entity;
			listeners.forEach(l -> l.selectionChanged(selected));
		}
	}

	/** Reloads images and notifies listeners that project files changed. */
	public void filesChanged() {
		assets.clear();
		listeners.forEach(Listener::filesChanged);
	}

	public void setPlaying(boolean playing) {
		this.playing = playing;
		fireState();
	}

	// ---- change notification -------------------------------------------------

	/**
	 * Records an undo step before a change. Consecutive checkpoints with the
	 * same non-null key (e.g. typing into one field) share a single step.
	 */
	public void checkpoint(String key) {
		if (key != null && key.equals(lastCheckpointKey)) {
			return;
		}
		lastCheckpointKey = key;
		push(undo, snapshot());
		redo.clear();
	}

	public void entityChanged(Entity entity) {
		markDirty();
		listeners.forEach(l -> l.entityChanged(entity));
	}

	public void structureChanged() {
		markDirty();
		listeners.forEach(Listener::sceneChanged);
	}

	private void markDirty() {
		if (!dirty) {
			dirty = true;
			fireState();
		}
	}

	private void fireState() {
		listeners.forEach(Listener::stateChanged);
	}

	// ---- editing operations --------------------------------------------------

	public Entity addEntity(Shape shape, boolean asChildOfSelection) {
		return addEntity(shape, asChildOfSelection, new Component[0]);
	}

	/** Adds a sprite entity: an empty entity drawn by a {@link SpriteRenderer}. */
	public Entity addSprite(boolean asChildOfSelection) {
		return addEntity(Shape.NONE, asChildOfSelection, new SpriteRenderer());
	}

	/** Adds a new entity with the given components under the root or the selection. */
	public Entity addEntity(Shape shape, boolean asChildOfSelection, Component... components) {
		checkpoint(null);
		Entity parent = asChildOfSelection && selection != null ? selection : scene.getRoot();
		String base = components.length > 0 && shape == Shape.NONE ? componentName(components[0])
				: defaultName(shape);
		Entity entity = new Entity(uniqueName(base), shape);
		for (Component component : components) {
			entity.addComponent(component);
		}
		switch (shape) {
		case CIRCLE:
			entity.setColor(0xf2c14e);
			break;
		case TEXT:
			entity.setText("TEXT");
			entity.setColor(0xffffff);
			break;
		default:
			entity.setColor(0x4fa3e0);
		}
		entity.setX(Math.round(scene.getWidth() / 2.0 - 8 - parent.worldX()));
		entity.setY(Math.round(scene.getHeight() / 2.0 - 8 - parent.worldY()));
		parent.addChild(entity);
		structureChanged();
		select(entity);
		return entity;
	}

	/** Saves the selection as {@code prefabs/<name>.prefab.json}; returns its project-relative path. */
	public String saveSelectionAsPrefab(String name) throws IOException {
		if (selection == null) {
			throw new IOException("Select an entity to save as a prefab");
		}
		Path file = project.savePrefab(name, selection);
		String relative = project.relativize(file);
		log("Saved prefab " + relative + " (scripts create it with scene.instantiate('" + relative + "', x, y))");
		filesChanged();
		return relative;
	}

	/** Adds a copy of a prefab to the top level of the scene at its saved position. */
	public Entity addPrefab(String relative) throws IOException {
		Entity entity = SceneIO.loadPrefab(project.resolve(relative));
		checkpoint(null);
		entity.setName(uniqueName(entity.getName()));
		scene.add(entity);
		structureChanged();
		select(entity);
		return entity;
	}

	public Entity duplicateSelection() {
		if (selection == null) {
			return null;
		}
		checkpoint(null);
		Entity copy = selection.copy();
		copy.setName(uniqueName(selection.getName()));
		copy.setX(copy.getX() + 4);
		copy.setY(copy.getY() + 4);
		selection.getParent().addChild(selection.indexInParent() + 1, copy);
		structureChanged();
		select(copy);
		return copy;
	}

	public void deleteSelection() {
		if (selection == null) {
			return;
		}
		checkpoint(null);
		Entity parent = selection.getParent();
		int index = selection.indexInParent();
		selection.detach();
		structureChanged();
		List<Entity> siblings = parent.getChildren();
		select(siblings.isEmpty() ? parent : siblings.get(Math.min(index, siblings.size() - 1)));
	}

	/** Moves the selection up ({@code -1}) or down ({@code +1}) among its siblings. */
	public void moveSelection(int offset) {
		if (selection == null) {
			return;
		}
		Entity parent = selection.getParent();
		int target = selection.indexInParent() + offset;
		if (target < 0 || target >= parent.getChildren().size()) {
			return;
		}
		checkpoint(null);
		parent.addChild(target, selection);
		structureChanged();
		reselect();
	}

	/** Makes the selection a child of its previous sibling, keeping its world position. */
	public void indentSelection() {
		if (selection == null || selection.indexInParent() == 0) {
			return;
		}
		Entity newParent = selection.getParent().getChildren().get(selection.indexInParent() - 1);
		checkpoint(null);
		reparent(selection, newParent, newParent.getChildren().size());
	}

	/** Moves the selection out of its parent, right after it, keeping its world position. */
	public void outdentSelection() {
		if (selection == null || scene.isRoot(selection.getParent())) {
			return;
		}
		Entity parent = selection.getParent();
		checkpoint(null);
		reparent(selection, parent.getParent(), parent.indexInParent() + 1);
	}

	private void reparent(Entity entity, Entity newParent, int index) {
		double worldX = entity.worldX();
		double worldY = entity.worldY();
		newParent.addChild(index, entity);
		entity.setX(worldX - newParent.worldX());
		entity.setY(worldY - newParent.worldY());
		structureChanged();
		reselect();
	}

	private void reselect() {
		Entity current = selection;
		selection = null;
		select(current);
	}

	static String defaultName(Shape shape) {
		if (shape == Shape.NONE) {
			return "Empty";
		}
		String name = shape.name().toLowerCase();
		return Character.toUpperCase(name.charAt(0)) + name.substring(1);
	}

	private static String componentName(Component component) {
		return component.getType().replace("Renderer", "");
	}

	String uniqueName(String base) {
		String stem = base.replaceAll(" \\d+$", "");
		if (scene.find(base) == null) {
			return base;
		}
		for (int i = 2;; i++) {
			String candidate = stem + " " + i;
			if (scene.find(candidate) == null) {
				return candidate;
			}
		}
	}

	// ---- undo / redo ---------------------------------------------------------

	public boolean canUndo() {
		return !undo.isEmpty();
	}

	public boolean canRedo() {
		return !redo.isEmpty();
	}

	public void undo() {
		restoreFrom(undo, redo);
	}

	public void redo() {
		restoreFrom(redo, undo);
	}

	private void restoreFrom(Deque<Snapshot> from, Deque<Snapshot> to) {
		if (from.isEmpty()) {
			return;
		}
		push(to, snapshot());
		Snapshot snapshot = from.pop();
		lastCheckpointKey = null;
		scene = snapshot.scene;
		selection = null;
		structureChanged();
		listeners.forEach(l -> l.entityChanged(null));
		select(snapshot.selection());
	}

	private static void push(Deque<Snapshot> stack, Snapshot snapshot) {
		stack.push(snapshot);
		while (stack.size() > MAX_UNDO) {
			stack.removeLast();
		}
	}

	private Snapshot snapshot() {
		List<Integer> path = new ArrayList<>();
		for (Entity e = selection; e != null && !scene.isRoot(e); e = e.getParent()) {
			path.add(0, e.indexInParent());
		}
		return new Snapshot(scene.copy(), path);
	}

	private static final class Snapshot {
		private final Scene scene;
		private final List<Integer> selectionPath;

		private Snapshot(Scene scene, List<Integer> selectionPath) {
			this.scene = scene;
			this.selectionPath = selectionPath;
		}

		private Entity selection() {
			Entity entity = scene.getRoot();
			for (int index : selectionPath) {
				entity = entity.getChildren().get(index);
			}
			return scene.isRoot(entity) ? null : entity;
		}
	}
}

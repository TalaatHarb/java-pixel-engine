package net.talaatharb.gameengine.scripting;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.customizers.ImportCustomizer;
import org.codehaus.groovy.runtime.InvokerHelper;

import groovy.lang.Binding;
import groovy.lang.GroovyClassLoader;
import groovy.lang.Script;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.talaatharb.gameengine.Game;
import net.talaatharb.gameengine.graphics.Renderable;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.logic.Updateable;

/**
 * Game logic written in Groovy. A script may define any of these hooks:
 * {@code reset()}, {@code update(dt)} (dt in seconds), {@code render(renderer)}
 * and {@code onReload()}. It can drive a whole game or be attached as a
 * component to a Java game.
 *
 * <p>
 * Scripts can read {@code game}, {@code input}, {@code keyboard},
 * {@code mouse}, {@code width} and {@code height}. Engine packages and the
 * {@code Keyboard}/{@code Mouse} constants are imported. Variables assigned
 * without {@code def} are kept in the binding, so they are shared between
 * hooks and survive hot reloads. The top-level body runs on every load.
 *
 * <p>
 * Errors never propagate into the game loop: a failing hook suspends the
 * script until it is reloaded, and a failed reload keeps the previous version.
 *
 * <p>
 * Compiled classes are shared by scripts with the same name and source, so
 * many instances of one script (e.g. on spawned bullets) compile only once;
 * each instance still has its own variables.
 */
@Slf4j
public class GameScript implements Updateable, Renderable {

	public static final long DEFAULT_RELOAD_CHECK_INTERVAL = 250_000_000L;

	private static final int COMPILED_CACHE_SIZE = 128;

	private static final Map<String, Class<?>> COMPILED = new LinkedHashMap<>(16, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Class<?>> eldest) {
			return size() > COMPILED_CACHE_SIZE;
		}
	};

	private static final Set<String> ENGINE_VARIABLES = Set.of("game", "input",
			"keyboard", "mouse", "width", "height");

	@Getter
	private final String name;

	@Getter
	private final Path file;

	private final String source;

	private final ClassLoader classLoader;

	private final EngineBinding binding = new EngineBinding();

	private Script script;

	private FileTime lastModified;

	/** When enabled, file scripts are reloaded during update after being saved. */
	@Getter
	@Setter
	private boolean hotReload;

	/** Minimum nanoseconds of game time between file modification checks. */
	@Getter
	@Setter
	private long reloadCheckInterval = DEFAULT_RELOAD_CHECK_INTERVAL;

	private long sinceReloadCheck;

	private boolean suspended;

	/** The most recent load or hook failure, cleared by a successful load. */
	@Getter
	private Throwable lastError;

	private GameScript(String name, Path file, String source) {
		this.name = name;
		this.file = file;
		this.source = source;
		this.classLoader = defaultClassLoader();
	}

	/** A script loaded from a file, with hot reload enabled. */
	public static GameScript fromFile(Path file) {
		GameScript script = new GameScript(file.getFileName().toString(), file, null);
		script.hotReload = true;
		return script;
	}

	public static GameScript fromResource(String resource) {
		try (InputStream in = defaultClassLoader().getResourceAsStream(resource)) {
			if (in == null) {
				throw new GameScriptException("Script resource not found: " + resource, null);
			}
			String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			return new GameScript(resource.substring(resource.lastIndexOf('/') + 1), null, text);
		} catch (IOException e) {
			throw new GameScriptException("Unable to read script resource: " + resource, e);
		}
	}

	public static GameScript fromString(String name, String source) {
		return new GameScript(name, null, source);
	}

	private static ClassLoader defaultClassLoader() {
		ClassLoader context = Thread.currentThread().getContextClassLoader();
		return context != null ? context : GameScript.class.getClassLoader();
	}

	/** Binds the script to a game, loading it on first use. Load failures are logged. */
	public GameScript attach(Game game) {
		binding.game = game;
		loadIfNeeded();
		return this;
	}

	/** Compiles the script and runs its top-level body; throws on failure. */
	public void load() {
		try {
			String text = readSource();
			Script next = InvokerHelper.createScript(compile(text), binding);
			next.run();
			script = next;
			suspended = false;
			lastError = null;
		} catch (IOException | RuntimeException | AssertionError e) {
			lastError = e;
			throw new GameScriptException("Unable to load script " + name, e);
		}
	}

	private Class<?> compile(String text) {
		String className = className();
		String key = System.identityHashCode(classLoader) + ":" + className + "\n" + text;
		synchronized (COMPILED) {
			Class<?> compiled = COMPILED.get(key);
			if (compiled != null) {
				return compiled;
			}
		}
		Class<?> compiled = new GroovyClassLoader(classLoader, compilerConfiguration()).parseClass(text, className);
		synchronized (COMPILED) {
			COMPILED.put(key, compiled);
		}
		return compiled;
	}

	/** Reloads the script; on failure the previous version keeps running. */
	public boolean reload() {
		boolean neverLoaded = script == null;
		try {
			load();
		} catch (GameScriptException e) {
			log.error("Reload of script {} failed; keeping the previous version", name, e.getCause());
			return false;
		}
		log.info("Reloaded script {}", name);
		call(neverLoaded ? "reset" : "onReload");
		return true;
	}

	/** Reloads a file script if it was modified since it was last read. */
	public boolean reloadIfChanged() {
		if (file == null) {
			return false;
		}
		try {
			if (Files.getLastModifiedTime(file).equals(lastModified)) {
				return false;
			}
		} catch (IOException e) {
			log.debug("Unable to check script {} for changes", file, e);
			return false;
		}
		return reload();
	}

	public void reset() {
		call("reset");
	}

	@Override
	public void update(long delta) {
		if (hotReload && file != null) {
			sinceReloadCheck += delta;
			if (sinceReloadCheck >= reloadCheckInterval) {
				sinceReloadCheck = 0;
				reloadIfChanged();
			}
		}
		call("update", delta / 1e9);
	}

	@Override
	public void render(Renderer renderer) {
		call("render", renderer);
	}

	/** Calls a hook if the script defines it; returns its result or null. */
	public Object call(String hook, Object... args) {
		loadIfNeeded();
		if (script == null || suspended
				|| script.getMetaClass().respondsTo(script, hook).isEmpty()) {
			return null;
		}
		try {
			return script.invokeMethod(hook, args);
		} catch (RuntimeException | AssertionError e) {
			suspended = true;
			lastError = e;
			log.error("Script {} failed in {}(); it is suspended until reloaded", name, hook, e);
			return null;
		}
	}

	/** Shares a value with the script as a variable. */
	public GameScript set(String variable, Object value) {
		binding.setVariable(variable, value);
		return this;
	}

	public Object get(String variable) {
		return binding.hasVariable(variable) ? binding.getVariable(variable) : null;
	}

	/** True if the last load or hook call failed. */
	public boolean isFailed() {
		return lastError != null;
	}

	private void loadIfNeeded() {
		if (script == null && lastError == null) {
			try {
				load();
			} catch (GameScriptException e) {
				log.error("Unable to load script {}", name, e.getCause());
			}
		}
	}

	private String readSource() throws IOException {
		if (file == null) {
			return source;
		}
		FileTime modified = Files.getLastModifiedTime(file);
		String text = Files.readString(file, StandardCharsets.UTF_8);
		lastModified = modified;
		return text;
	}

	private String className() {
		String base = name.endsWith(".groovy") ? name.substring(0, name.length() - 7) : name;
		StringBuilder result = new StringBuilder("Script_");
		for (char c : base.toCharArray()) {
			result.append(Character.isJavaIdentifierPart(c) ? c : '_');
		}
		// The prefix keeps the class name from shadowing a script variable of the same name.
		return result.append(".groovy").toString();
	}

	private static CompilerConfiguration compilerConfiguration() {
		ImportCustomizer imports = new ImportCustomizer();
		imports.addStarImports("net.talaatharb.gameengine",
				"net.talaatharb.gameengine.graphics",
				"net.talaatharb.gameengine.input",
				"net.talaatharb.gameengine.logic",
				"net.talaatharb.gameengine.physics",
				"net.talaatharb.gameengine.scene",
				"net.talaatharb.gameengine.scene.components");
		imports.addStaticStars("net.talaatharb.gameengine.input.Keyboard",
				"net.talaatharb.gameengine.input.Mouse");
		CompilerConfiguration config = new CompilerConfiguration();
		config.addCompilationCustomizers(imports);
		return config;
	}

	private static final class EngineBinding extends Binding {
		private Game game;

		@Override
		public Object getVariable(String variable) {
			switch (variable) {
			case "game":
				return game;
			case "input":
				return game == null ? null : game.getInput();
			case "keyboard":
				return game == null || game.getInput() == null ? null
						: game.getInput().getKeyboard();
			case "mouse":
				return game == null || game.getInput() == null ? null
						: game.getInput().getMouse();
			case "width":
				return game == null ? 0 : game.getWidth();
			case "height":
				return game == null ? 0 : game.getHeight();
			default:
				return super.getVariable(variable);
			}
		}

		@Override
		public boolean hasVariable(String variable) {
			return ENGINE_VARIABLES.contains(variable) || super.hasVariable(variable);
		}

		@Override
		public void setVariable(String variable, Object value) {
			if (ENGINE_VARIABLES.contains(variable)) {
				throw new IllegalArgumentException(
						"'" + variable + "' is provided by the engine and is read-only");
			}
			super.setVariable(variable, value);
		}
	}
}

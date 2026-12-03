package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;

import io.github.andrewauclair.moderndocking.Dockable;
import io.github.andrewauclair.moderndocking.DockingRegion;
import io.github.andrewauclair.moderndocking.app.DockableMenuItem;
import io.github.andrewauclair.moderndocking.app.Docking;
import io.github.andrewauclair.moderndocking.app.RootDockingPanel;
import io.github.andrewauclair.moderndocking.ext.ui.DockingUI;
import net.talaatharb.gameengine.scene.Scene;

/**
 * The editor window: hierarchy on the left, scene view in the middle,
 * inspector on the right and assets / console at the bottom. Every panel can
 * be dragged to another area, tabbed, or undocked into its own window.
 */
public class EditorFrame extends JFrame implements EditorContext.Listener {
	private static final long serialVersionUID = 1L;

	private final EditorContext context;
	private final ConsolePanel console;
	private final HierarchyPanel hierarchy;
	private final SceneViewPanel sceneView;
	private final InspectorPanel inspector;
	private final AssetsPanel assets;
	private final Map<Path, ScriptEditorPanel> scripts = new LinkedHashMap<>();
	private final List<JMenuItem> editOnly = new ArrayList<>();
	private JMenuItem undo;
	private JMenuItem redo;
	private JMenuItem play;
	private JMenuItem buildItem;
	private JMenuItem cancelBuild;
	private volatile GameBuilder builder;

	public EditorFrame(Project project) {
		super("Pixel Editor");
		context = new EditorContext(project);
		setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				exit();
			}
		});

		Docking.initialize(this);
		DockingUI.initialize();
		add(new RootDockingPanel(this), BorderLayout.CENTER);

		console = new ConsolePanel(context);
		hierarchy = new HierarchyPanel(context);
		sceneView = new SceneViewPanel(context);
		inspector = new InspectorPanel(context);
		assets = new AssetsPanel(context, this::openScene);
		context.setScriptOpener(this::openScript);
		context.addListener(this);
		ConsoleRedirect.setSink(context::log);

		setJMenuBar(createMenus());
		java.awt.Rectangle screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
				.getMaximumWindowBounds();
		setSize(Math.min(1440, screen.width * 9 / 10), Math.min(900, screen.height * 9 / 10));
		setLocationRelativeTo(null);
		defaultLayout();

		try {
			context.openScene(project.defaultScene());
		} catch (IOException | RuntimeException e) {
			context.log("Could not open a scene: " + e.getMessage());
		}
		context.log("Project: " + project.getRoot());
	}

	public EditorContext getContext() {
		return context;
	}

	public SceneViewPanel getSceneView() {
		return sceneView;
	}

	// ---- layout --------------------------------------------------------------

	private void defaultLayout() {
		Docking.dock(sceneView, this);
		Docking.dock(hierarchy, sceneView, DockingRegion.WEST, 0.24);
		Docking.dock(assets, this, DockingRegion.SOUTH, 0.28);
		Docking.dock(console, assets, DockingRegion.CENTER);
		Docking.dock(inspector, this, DockingRegion.EAST, 0.22);
		for (ScriptEditorPanel editor : scripts.values()) {
			dockScript(editor);
		}
		Docking.bringToFront(assets);
		Docking.bringToFront(sceneView);
	}

	private void resetLayout() {
		List<Dockable> panels = new ArrayList<>(List.of(sceneView, hierarchy, assets, console, inspector));
		panels.addAll(scripts.values());
		for (Dockable panel : panels) {
			if (Docking.isDocked(panel)) {
				Docking.undock(panel);
			}
		}
		defaultLayout();
	}

	private void dockScript(ScriptEditorPanel editor) {
		ScriptEditorPanel sibling = scripts.values().stream()
				.filter(other -> other != editor && Docking.isDocked(other)).findFirst().orElse(null);
		if (sibling != null) {
			Docking.dock(editor, sibling, DockingRegion.CENTER);
		} else if (Docking.isDocked(sceneView)) {
			Docking.dock(editor, sceneView, DockingRegion.CENTER);
		} else {
			Docking.dock(editor, this);
		}
	}

	public void openScript(Path file) {
		Path key = file.toAbsolutePath().normalize();
		ScriptEditorPanel editor = scripts.computeIfAbsent(key, f -> new ScriptEditorPanel(context, f));
		if (!Docking.isDocked(editor)) {
			editor.load();
			dockScript(editor);
		}
		Docking.bringToFront(editor);
		editor.focusEditor();
	}

	// ---- menus ---------------------------------------------------------------

	private JMenuBar createMenus() {
		JMenuBar bar = new JMenuBar();

		JMenu file = new JMenu("File");
		item(file, "New Scene\u2026", KeyEvent.VK_N, 0, true, this::newScene);
		item(file, "Open Scene\u2026", KeyEvent.VK_O, 0, true, this::chooseScene);
		item(file, "Save Scene", KeyEvent.VK_S, 0, false, this::saveScene);
		item(file, "Save Scene As\u2026", KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK, false,
				this::saveSceneAs);
		item(file, "Save All Scripts", 0, 0, false, this::saveScripts);
		file.addSeparator();
		item(file, "New Project\u2026", KeyEvent.VK_N, InputEvent.SHIFT_DOWN_MASK, true, this::newProject);
		item(file, "Open Project\u2026", KeyEvent.VK_O, InputEvent.SHIFT_DOWN_MASK, true, this::chooseProject);
		file.addSeparator();
		item(file, "Exit", 0, 0, false, this::exit);
		bar.add(file);

		JMenu edit = new JMenu("Edit");
		undo = item(edit, "Undo", KeyEvent.VK_Z, 0, true, context::undo);
		redo = item(edit, "Redo", KeyEvent.VK_Y, 0, true, context::redo);
		edit.addSeparator();
		item(edit, "Duplicate", KeyEvent.VK_D, 0, true, context::duplicateSelection);
		item(edit, "Delete", 0, 0, true, context::deleteSelection);
		bar.add(edit);

		JMenu game = new JMenu("Game");
		play = item(game, "Play", KeyEvent.VK_P, 0, false, sceneView::togglePlay);
		bar.add(game);

		JMenu build = new JMenu("Build");
		buildItem = item(build, "Build Project\u2026", KeyEvent.VK_B, 0, true, this::buildProject);
		cancelBuild = item(build, "Cancel Build", 0, 0, false, this::cancelBuild);
		item(build, "Open Release Folder", 0, 0, false, this::openReleaseFolder);
		bar.add(build);

		JMenu window = new JMenu("Window");
		window.add(new DockableMenuItem(hierarchy));
		window.add(new DockableMenuItem(sceneView));
		window.add(new DockableMenuItem(inspector));
		window.add(new DockableMenuItem(assets));
		window.add(new DockableMenuItem(console));
		window.addSeparator();
		item(window, "Reset Layout", 0, 0, false, this::resetLayout);
		bar.add(window);

		stateChanged();
		return bar;
	}

	private JMenuItem item(JMenu menu, String text, int key, int extraModifiers, boolean editOnly,
			Runnable action) {
		JMenuItem item = new JMenuItem(text);
		if (key != 0) {
			item.setAccelerator(KeyStroke.getKeyStroke(key, InputEvent.CTRL_DOWN_MASK | extraModifiers));
		}
		item.addActionListener(e -> action.run());
		menu.add(item);
		if (editOnly) {
			this.editOnly.add(item);
		}
		return item;
	}

	@Override
	public void stateChanged() {
		boolean editing = !context.isPlaying();
		editOnly.forEach(item -> item.setEnabled(editing));
		if (undo != null) {
			undo.setEnabled(editing && context.canUndo());
			redo.setEnabled(editing && context.canRedo());
			play.setText(context.isPlaying() ? "Stop" : "Play");
			buildItem.setEnabled(editing && builder == null);
			cancelBuild.setEnabled(builder != null);
		}
		setTitle("Pixel Editor - " + context.getProject().getName() + " - " + context.getTitle());
	}

	@Override
	public void sceneChanged() {
		stateChanged();
	}

	@Override
	public void entityChanged(net.talaatharb.gameengine.scene.Entity entity) {
		stateChanged();
	}

	// ---- scene files ---------------------------------------------------------

	private void newScene() {
		if (!confirmScene()) {
			return;
		}
		String name = JOptionPane.showInputDialog(this, "Scene name (letters, digits, _)", "level");
		if (name != null && !name.isBlank()) {
			try {
				Path file = context.getProject().createScene(name.trim());
				context.filesChanged();
				context.openScene(file);
			} catch (IOException e) {
				error("New scene", e);
			}
		}
	}

	private void chooseScene() {
		JFileChooser chooser = new JFileChooser(context.getProject().getScenesDir().toFile());
		chooser.setFileFilter(new FileNameExtensionFilter("Scenes (*.scene.json)", "json"));
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			openScene(chooser.getSelectedFile().toPath());
		}
	}

	public void openScene(Path file) {
		if (file.equals(context.getScenePath()) || !confirmScene()) {
			return;
		}
		sceneView.stop();
		try {
			context.openScene(file);
			context.log("Opened " + context.getProject().relativize(file));
		} catch (IOException | RuntimeException e) {
			error("Open scene", e);
		}
	}

	private boolean saveScene() {
		if (context.getScenePath() == null) {
			return saveSceneAs();
		}
		try {
			context.saveScene();
			return true;
		} catch (IOException e) {
			error("Save scene", e);
			return false;
		}
	}

	private boolean saveSceneAs() {
		boolean prefab = context.isEditingPrefab();
		Path dir = prefab ? context.getProject().getPrefabsDir() : context.getProject().getScenesDir();
		String suffix = prefab ? Project.PREFAB_SUFFIX : Project.SCENE_SUFFIX;
		JFileChooser chooser = new JFileChooser(dir.toFile());
		Scene scene = context.getScene();
		chooser.setSelectedFile(dir.resolve(scene.getName().replaceAll("[^A-Za-z0-9_]", "_") + suffix).toFile());
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return false;
		}
		Path file = chooser.getSelectedFile().toPath();
		if (!file.getFileName().toString().endsWith(suffix)) {
			file = file.resolveSibling(file.getFileName() + suffix);
		}
		try {
			context.saveSceneAs(file);
			context.filesChanged();
			return true;
		} catch (IOException e) {
			error("Save scene", e);
			return false;
		}
	}

	private void saveScripts() {
		scripts.values().stream().filter(ScriptEditorPanel::isDirty).forEach(ScriptEditorPanel::save);
	}

	private boolean confirmScene() {
		if (!context.isDirty()) {
			return true;
		}
		int choice = JOptionPane.showConfirmDialog(this, "Save changes to " + context.getTitle()
				.replace(" *", "") + "?", "Unsaved scene", JOptionPane.YES_NO_CANCEL_OPTION);
		return choice == JOptionPane.NO_OPTION || choice == JOptionPane.YES_OPTION && saveScene();
	}

	private boolean confirmScripts() {
		return scripts.values().stream().allMatch(ScriptEditorPanel::confirmClose);
	}

	private void newProject() {
		JFileChooser chooser = new JFileChooser(context.getProject().getRoot().getParent() == null ? null
				: context.getProject().getRoot().getParent().toFile());
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		chooser.setDialogTitle("New project: choose an empty folder or type a new folder name");
		chooser.setApproveButtonText("Create");
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		Path dir = chooser.getSelectedFile().toPath();
		if (Project.isProject(dir)) {
			int choice = JOptionPane.showConfirmDialog(this, dir + " already contains a project. Open it?",
					"New Project", JOptionPane.YES_NO_OPTION);
			if (choice == JOptionPane.YES_OPTION) {
				openProject(dir, false);
			}
			return;
		}
		openProject(dir, true);
	}

	private void chooseProject() {
		JFileChooser chooser = new JFileChooser(context.getProject().getRoot().toFile());
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		chooser.setDialogTitle("Open a project folder");
		if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		Path dir = chooser.getSelectedFile().toPath();
		boolean create = false;
		if (!Project.isProject(dir)) {
			int choice = JOptionPane.showConfirmDialog(this, dir + " is not a project. Create a new project there?",
					"Open Project", JOptionPane.YES_NO_OPTION);
			if (choice != JOptionPane.YES_OPTION) {
				return;
			}
			create = true;
		}
		openProject(dir, create);
	}

	public void openProject(Path dir, boolean create) {
		if (builder != null) {
			JOptionPane.showMessageDialog(this, "Wait for the build to finish or cancel it first.");
			return;
		}
		if (!confirmScene() || !confirmScripts()) {
			return;
		}
		sceneView.stop();
		try {
			Project project = create ? Project.create(dir) : new Project(dir);
			for (ScriptEditorPanel editor : scripts.values()) {
				if (Docking.isDocked(editor)) {
					Docking.undock(editor);
				}
				Docking.deregisterDockable(editor);
			}
			scripts.clear();
			context.setProject(project);
			context.openScene(project.defaultScene());
			context.log((create ? "Created project: " : "Project: ") + project.getRoot());
		} catch (IOException | RuntimeException e) {
			error(create ? "New project" : "Open project", e);
		}
	}

	// ---- build ---------------------------------------------------------------

	private void buildProject() {
		if (builder != null || !confirmScene() || !confirmScripts()) {
			return;
		}
		Project project = context.getProject();
		BuildSettings settings;
		BuildDialog.Options options;
		try {
			settings = BuildSettings.load(project);
			options = BuildDialog.show(this, project, settings);
		} catch (IOException e) {
			error("Build", e);
			return;
		}
		if (options == null) {
			return;
		}
		GameBuilder job = new GameBuilder(project, settings, context::log);
		builder = job;
		stateChanged();
		context.log("Building " + settings.appName() + " " + settings.getVersion() + "\u2026");
		Thread thread = new Thread(() -> {
			GameBuilder.Result result = null;
			Exception failure = null;
			try {
				result = job.build(options.installEngine, options.offline);
			} catch (IOException | InterruptedException | RuntimeException e) {
				failure = e;
			}
			GameBuilder.Result done = result;
			Exception error = failure;
			SwingUtilities.invokeLater(() -> buildFinished(done, error));
		}, "project-build");
		thread.setDaemon(true);
		thread.start();
	}

	private void buildFinished(GameBuilder.Result result, Exception failure) {
		builder = null;
		stateChanged();
		context.filesChanged();
		if (failure instanceof InterruptedException) {
			context.log("Build cancelled.");
			return;
		}
		if (failure != null) {
			error("Build", failure);
			return;
		}
		context.log("Build finished. Run " + result.getAppImage());
		Object[] choices = { "Open Folder", "Close" };
		int choice = JOptionPane.showOptionDialog(this,
				"<html>Built a portable game:<br>" + result.getAppImage() + "<br><br>Release archive:<br>"
						+ result.getZip() + "</html>",
				"Build Project", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, choices,
				choices[0]);
		if (choice == 0) {
			openFolder(result.getZip().getParent());
		}
	}

	private void cancelBuild() {
		GameBuilder job = builder;
		if (job != null) {
			context.log("Cancelling build\u2026");
			job.cancel();
		}
	}

	private void openReleaseFolder() {
		Path release = context.getProject().getRoot().resolve("build").resolve("release");
		if (!java.nio.file.Files.isDirectory(release)) {
			JOptionPane.showMessageDialog(this, "Nothing has been built yet. Use Build > Build Project.");
			return;
		}
		openFolder(release);
	}

	private void openFolder(Path dir) {
		try {
			java.awt.Desktop.getDesktop().open(dir.toFile());
		} catch (IOException | RuntimeException e) {
			context.log("Could not open " + dir + ": " + e.getMessage());
		}
	}

	private void exit() {
		if (!confirmScene() || !confirmScripts()) {
			return;
		}
		cancelBuild();
		sceneView.stop();
		dispose();
		System.exit(0);
	}

	private void error(String title, Exception e) {
		context.log(title + " failed: " + e.getMessage());
		JOptionPane.showMessageDialog(this, e.getMessage(), title, JOptionPane.ERROR_MESSAGE);
	}
}

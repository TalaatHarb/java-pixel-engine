package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.components.ScriptComponent;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;

/** Browses the project folder; scenes, prefabs and scripts open on double-click. */
public class AssetsPanel extends DockPanel implements EditorContext.Listener {
	private static final long serialVersionUID = 1L;

	private final EditorContext context;
	private final Consumer<Path> sceneOpener;
	private final DefaultTreeModel model = new DefaultTreeModel(new DefaultMutableTreeNode());
	private final JTree tree = new JTree(model);
	private final JButton assign = new JButton("Assign to Selection");

	public AssetsPanel(EditorContext context, Consumer<Path> sceneOpener) {
		super("assets", "Assets");
		this.context = context;
		this.sceneOpener = sceneOpener;

		JToolBar toolbar = new JToolBar();
		toolbar.setFloatable(false);
		JButton refresh = new JButton("Refresh");
		refresh.addActionListener(e -> refresh());
		JButton newScript = new JButton("New Script\u2026");
		newScript.addActionListener(e -> newScript());
		JButton newScene = new JButton("New Scene\u2026");
		newScene.addActionListener(e -> newScene());
		assign.setToolTipText("Assign the selected script or image to the selected entity, or add the selected prefab to the scene");
		assign.addActionListener(e -> assignAsset());
		toolbar.add(refresh);
		toolbar.add(newScript);
		toolbar.add(newScene);
		toolbar.addSeparator();
		toolbar.add(assign);
		add(toolbar, BorderLayout.NORTH);

		tree.setRootVisible(true);
		tree.setShowsRootHandles(true);
		tree.setCellRenderer(new FileRenderer());
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					TreePath path = tree.getPathForLocation(e.getX(), e.getY());
					Path file = path == null ? null : fileOf(path.getLastPathComponent());
					if (file != null) {
						open(file);
					}
				}
			}
		});
		tree.addTreeSelectionListener(e -> updateAssign());
		add(new JScrollPane(tree), BorderLayout.CENTER);

		context.addListener(this);
		refresh();
	}

	public void refresh() {
		Path root = context.getProject().getRoot();
		DefaultMutableTreeNode node = new DefaultMutableTreeNode(root);
		addChildren(node, root);
		model.setRoot(node);
		for (int row = 0; row < tree.getRowCount(); row++) {
			tree.expandRow(row);
		}
		updateAssign();
	}

	private void addChildren(DefaultMutableTreeNode parent, Path dir) {
		List<Path> children;
		try (Stream<Path> files = Files.list(dir)) {
			children = files.filter(f -> !f.getFileName().toString().startsWith("."))
					.filter(f -> !(dir.equals(context.getProject().getRoot())
							&& f.getFileName().toString().equals("build") && Files.isDirectory(f)))
					.sorted((a, b) -> Files.isDirectory(a) == Files.isDirectory(b) ? a.compareTo(b)
							: Files.isDirectory(a) ? -1 : 1)
					.collect(Collectors.toList());
		} catch (IOException e) {
			context.log("Could not list " + dir + ": " + e.getMessage());
			return;
		}
		for (Path child : children) {
			DefaultMutableTreeNode node = new DefaultMutableTreeNode(child);
			parent.add(node);
			if (Files.isDirectory(child)) {
				addChildren(node, child);
			}
		}
	}

	private void open(Path file) {
		String name = file.getFileName().toString();
		if (name.endsWith(Project.SCRIPT_SUFFIX)) {
			context.openScript(context.getProject().relativize(file));
		} else if (name.endsWith(Project.SCENE_SUFFIX) || Project.isPrefab(file)) {
			sceneOpener.accept(file);
		}
	}

	private Path selectedAsset() {
		TreePath path = tree.getSelectionPath();
		Path file = path == null ? null : fileOf(path.getLastPathComponent());
		return file != null && (file.toString().endsWith(Project.SCRIPT_SUFFIX) || Project.isImage(file)
				|| Project.isPrefab(file)) ? file : null;
	}

	/**
	 * Scripts become the entity's script, or an extra {@link ScriptComponent}
	 * when it already has one; images set (or add) its {@link SpriteRenderer};
	 * prefabs are added to the scene.
	 */
	private void assignAsset() {
		Path file = selectedAsset();
		Entity entity = context.getSelection();
		if (file != null && Project.isPrefab(file) && !context.isPlaying()) {
			try {
				context.addPrefab(context.getProject().relativize(file));
			} catch (IOException | RuntimeException e) {
				JOptionPane.showMessageDialog(this, e.getMessage(), "Add prefab", JOptionPane.ERROR_MESSAGE);
			}
			return;
		}
		if (file == null || entity == null || context.isPlaying()) {
			return;
		}
		String relative = context.getProject().relativize(file);
		context.checkpoint(null);
		if (Project.isImage(file)) {
			SpriteRenderer sprite = entity.getComponent(SpriteRenderer.class);
			if (sprite == null) {
				sprite = entity.addComponent(new SpriteRenderer());
			}
			sprite.setImage(relative);
		} else if (entity.getScript() == null || entity.getScript().equals(relative)) {
			entity.setScript(relative);
		} else {
			entity.addComponent(new ScriptComponent()).setPath(relative);
		}
		context.entityChanged(entity);
		context.log("Assigned " + relative + " to " + entity.getName());
	}

	private void updateAssign() {
		Path file = selectedAsset();
		boolean prefab = file != null && Project.isPrefab(file);
		assign.setText(prefab ? "Add to Scene" : "Assign to Selection");
		assign.setEnabled(file != null && (prefab || context.getSelection() != null) && !context.isPlaying());
	}

	private void newScript() {
		String name = JOptionPane.showInputDialog(this, "Script name (letters, digits, _)", "script");
		if (name != null && !name.isBlank()) {
			try {
				Path file = context.getProject().createScript(name.trim());
				context.log("Created " + context.getProject().relativize(file));
				context.filesChanged();
				context.openScript(context.getProject().relativize(file));
			} catch (IOException e) {
				JOptionPane.showMessageDialog(this, e.getMessage(), "New script",
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	private void newScene() {
		String name = JOptionPane.showInputDialog(this, "Scene name (letters, digits, _)", "level");
		if (name != null && !name.isBlank()) {
			try {
				Path file = context.getProject().createScene(name.trim());
				context.log("Created " + context.getProject().relativize(file));
				context.filesChanged();
				sceneOpener.accept(file);
			} catch (IOException e) {
				JOptionPane.showMessageDialog(this, e.getMessage(), "New scene",
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	private static Path fileOf(Object node) {
		Object value = ((DefaultMutableTreeNode) node).getUserObject();
		return value instanceof Path && Files.isRegularFile((Path) value) ? (Path) value : null;
	}

	@Override
	public void filesChanged() {
		refresh();
	}

	@Override
	public void selectionChanged(Entity selection) {
		updateAssign();
	}

	@Override
	public void stateChanged() {
		updateAssign();
	}

	private final class FileRenderer extends DefaultTreeCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected,
				boolean expanded, boolean leaf, int row, boolean hasFocus) {
			Object user = ((DefaultMutableTreeNode) value).getUserObject();
			String text = "";
			boolean directory = false;
			if (user instanceof Path) {
				Path path = (Path) user;
				directory = Files.isDirectory(path);
				text = path.equals(context.getProject().getRoot()) ? context.getProject().getName()
						: path.getFileName().toString();
			}
			super.getTreeCellRendererComponent(tree, text, selected, expanded, leaf, row, hasFocus);
			setIcon(UIManager.getIcon(directory ? (expanded ? "Tree.openIcon" : "Tree.closedIcon")
					: "Tree.leafIcon"));
			return this;
		}
	}
}

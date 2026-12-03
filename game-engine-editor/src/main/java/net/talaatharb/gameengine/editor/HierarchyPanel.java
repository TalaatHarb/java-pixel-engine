package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.event.TreeModelEvent;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Shape;
import net.talaatharb.gameengine.scene.components.SpriteRenderer;

/** Scene hierarchy tree with add / duplicate / delete / reorder actions. */
public class HierarchyPanel extends DockPanel implements EditorContext.Listener {
	private static final long serialVersionUID = 1L;

	private final EditorContext context;
	private final SceneTreeModel model;
	private final JTree tree;
	private final List<JComponent> editControls = new ArrayList<>();
	private final JPopupMenu contextMenu = new JPopupMenu();
	private boolean syncing;

	public HierarchyPanel(EditorContext context) {
		super("hierarchy", "Hierarchy");
		this.context = context;
		model = new SceneTreeModel();
		tree = new JTree(model);

		tree.setRootVisible(true);
		tree.setShowsRootHandles(true);
		tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
		tree.setCellRenderer(new EntityRenderer());
		tree.addTreeSelectionListener(e -> {
			if (!syncing) {
				TreePath path = tree.getSelectionPath();
				context.select(path == null ? null : (Entity) path.getLastPathComponent());
			}
		});
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				Entity entity = context.getSelection();
				if (e.getClickCount() == 2 && entity != null && entity.getScript() != null) {
					context.openScript(entity.getScript());
				}
			}

			@Override
			public void mousePressed(MouseEvent e) {
				showContextMenu(e);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				showContextMenu(e);
			}

			private void showContextMenu(MouseEvent e) {
				if (e.isPopupTrigger() && tree.isEnabled()) {
					TreePath path = tree.getPathForLocation(e.getX(), e.getY());
					if (path != null) {
						tree.setSelectionPath(path);
					}
					contextMenu.show(tree, e.getX(), e.getY());
				}
			}
		});
		bind(KeyEvent.VK_DELETE, "delete", context::deleteSelection);

		JPopupMenu addMenu = new JPopupMenu();
		JPopupMenu editMenu = new JPopupMenu();
		fillAddMenu(addMenu);
		fillEditMenu(editMenu);
		fillAddMenu(contextMenu);
		contextMenu.addSeparator();
		fillEditMenu(contextMenu);

		JToolBar toolbar = new JToolBar();
		toolbar.setFloatable(false);
		JButton add = button(toolbar, "Add \u25BE", "Add an entity", null);
		add.addActionListener(e -> addMenu.show(add, 0, add.getHeight()));
		JButton edit = button(toolbar, "Edit \u25BE", "Duplicate, delete, reorder and reparent", null);
		edit.addActionListener(e -> editMenu.show(edit, 0, edit.getHeight()));
		toolbar.addSeparator();
		button(toolbar, "\u2191", "Move up", () -> context.moveSelection(-1));
		button(toolbar, "\u2193", "Move down", () -> context.moveSelection(1));

		add(toolbar, BorderLayout.NORTH);
		add(new JScrollPane(tree), BorderLayout.CENTER);
		context.addListener(this);
		sceneChanged();
	}

	private void fillAddMenu(JPopupMenu menu) {
		for (Shape shape : Shape.values()) {
			menuItem(menu, "Add " + label(shape), () -> context.addEntity(shape, false));
		}
		menuItem(menu, "Add Sprite", () -> context.addSprite(false));
		menu.addSeparator();
		for (Shape shape : Shape.values()) {
			menuItem(menu, "Add " + label(shape) + " as Child", () -> context.addEntity(shape, true));
		}
		menuItem(menu, "Add Sprite as Child", () -> context.addSprite(true));
	}

	private void fillEditMenu(JPopupMenu menu) {
		menuItem(menu, "Duplicate", context::duplicateSelection);
		menuItem(menu, "Delete", context::deleteSelection);
		menuItem(menu, "Save as Prefab\u2026", this::saveAsPrefab);
		menu.addSeparator();
		menuItem(menu, "Move Up", () -> context.moveSelection(-1));
		menuItem(menu, "Move Down", () -> context.moveSelection(1));
		menuItem(menu, "Make Child of Previous", context::indentSelection);
		menuItem(menu, "Move Out of Parent", context::outdentSelection);
	}

	private void saveAsPrefab() {
		Entity entity = context.getSelection();
		if (entity == null) {
			return;
		}
		String suggestion = entity.getName().replaceAll("[^A-Za-z0-9_]", "_").toLowerCase();
		String name = JOptionPane.showInputDialog(this, "Prefab name (letters, digits, _)", suggestion);
		if (name == null || name.isBlank()) {
			return;
		}
		try {
			if (java.nio.file.Files.exists(context.getProject().prefabFile(name.trim()))
					&& JOptionPane.showConfirmDialog(this, "Replace the existing prefab " + name.trim() + "?",
							"Save as Prefab", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
				return;
			}
			context.saveSelectionAsPrefab(name.trim());
		} catch (java.io.IOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage(), "Save as Prefab", JOptionPane.ERROR_MESSAGE);
		}
	}

	private static void menuItem(JPopupMenu menu, String text, Runnable action) {
		JMenuItem item = new JMenuItem(text);
		item.addActionListener(e -> action.run());
		menu.add(item);
	}

	private static String label(Shape shape) {
		return EditorContext.defaultName(shape);
	}

	private JButton button(JToolBar toolbar, String text, String tooltip, Runnable action) {
		JButton button = new JButton(text);
		button.setToolTipText(tooltip);
		button.setMargin(new java.awt.Insets(2, 3, 2, 3));
		if (action != null) {
			button.addActionListener(e -> action.run());
		}
		toolbar.add(button);
		editControls.add(button);
		return button;
	}

	private void bind(int key, String name, Runnable action) {
		tree.getInputMap().put(KeyStroke.getKeyStroke(key, 0), name);
		tree.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				if (!context.isPlaying()) {
					action.run();
				}
			}
		});
	}

	@Override
	public void sceneChanged() {
		syncing = true;
		try {
			model.structureChanged();
			for (int row = 0; row < tree.getRowCount(); row++) {
				tree.expandRow(row);
			}
			selectInTree(context.getSelection());
		} finally {
			syncing = false;
		}
	}

	@Override
	public void selectionChanged(Entity selection) {
		syncing = true;
		try {
			selectInTree(selection);
		} finally {
			syncing = false;
		}
	}

	@Override
	public void entityChanged(Entity entity) {
		model.nodeChanged(entity == null ? context.getScene().getRoot() : entity);
	}

	@Override
	public void stateChanged() {
		boolean editable = !context.isPlaying();
		tree.setEnabled(editable);
		editControls.forEach(c -> c.setEnabled(editable));
	}

	private void selectInTree(Entity entity) {
		if (entity == null) {
			tree.clearSelection();
			return;
		}
		TreePath path = pathOf(entity);
		tree.setSelectionPath(path);
		tree.scrollPathToVisible(path);
	}

	private static TreePath pathOf(Entity entity) {
		List<Object> nodes = new ArrayList<>();
		for (Entity e = entity; e != null; e = e.getParent()) {
			nodes.add(0, e);
		}
		return new TreePath(nodes.toArray());
	}

	private final class SceneTreeModel implements TreeModel {
		private final List<TreeModelListener> listeners = new ArrayList<>();

		@Override
		public Object getRoot() {
			return context.getScene().getRoot();
		}

		@Override
		public Object getChild(Object parent, int index) {
			return ((Entity) parent).getChildren().get(index);
		}

		@Override
		public int getChildCount(Object parent) {
			return ((Entity) parent).getChildren().size();
		}

		@Override
		public boolean isLeaf(Object node) {
			return ((Entity) node).getChildren().isEmpty();
		}

		@Override
		public void valueForPathChanged(TreePath path, Object newValue) {
			// Renaming is done in the inspector.
		}

		@Override
		public int getIndexOfChild(Object parent, Object child) {
			return ((Entity) parent).getChildren().indexOf(child);
		}

		@Override
		public void addTreeModelListener(TreeModelListener l) {
			listeners.add(l);
		}

		@Override
		public void removeTreeModelListener(TreeModelListener l) {
			listeners.remove(l);
		}

		void structureChanged() {
			TreeModelEvent event = new TreeModelEvent(this, new Object[] { getRoot() });
			new ArrayList<>(listeners).forEach(l -> l.treeStructureChanged(event));
		}

		void nodeChanged(Entity entity) {
			TreeModelEvent event;
			if (entity.getParent() == null) {
				event = new TreeModelEvent(this, new Object[] { entity });
			} else {
				event = new TreeModelEvent(this, pathOf(entity.getParent()),
						new int[] { entity.indexInParent() }, new Object[] { entity });
			}
			new ArrayList<>(listeners).forEach(l -> l.treeNodesChanged(event));
		}
	}

	private final class EntityRenderer extends DefaultTreeCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected,
				boolean expanded, boolean leaf, int row, boolean hasFocus) {
			Entity entity = (Entity) value;
			boolean root = context.getScene().isRoot(entity);
			String text = root ? context.getScene().getName() : entity.getName();
			if (!root && entity.getScript() != null) {
				text += "  \u2699";
			}
			super.getTreeCellRendererComponent(tree, text, selected, expanded, leaf, row, hasFocus);
			setFont(tree.getFont().deriveFont(root ? Font.BOLD : Font.PLAIN));
			setIcon(root ? null : new ShapeIcon(entity));
			if (!root && !entity.isVisible() && !selected) {
				setForeground(Color.GRAY);
			}
			return this;
		}
	}

	private static final class ShapeIcon implements Icon {
		private final Shape shape;
		private final Color color;
		private final boolean sprite;

		ShapeIcon(Entity entity) {
			shape = entity.getShape();
			color = new Color(entity.getColor());
			sprite = entity.hasComponent(SpriteRenderer.class);
		}

		@Override
		public void paintIcon(Component c, Graphics graphics, int x, int y) {
			Graphics g = graphics.create();
			g.setColor(color);
			if (shape == Shape.NONE) {
				if (sprite) {
					g.setColor(new Color(0xe07a5f));
					g.fillRect(x + 1, y + 1, 5, 5);
					g.fillRect(x + 6, y + 6, 5, 5);
					g.setColor(new Color(0x81b29a));
					g.fillRect(x + 6, y + 1, 5, 5);
					g.fillRect(x + 1, y + 6, 5, 5);
				} else {
					g.setColor(Color.GRAY);
					g.drawRect(x + 1, y + 1, 9, 9);
				}
				g.dispose();
				return;
			}
			switch (shape) {
			case CIRCLE:
				g.fillOval(x + 1, y + 1, 10, 10);
				break;
			case TEXT:
				g.setFont(c.getFont().deriveFont(Font.BOLD, 11f));
				g.drawString("T", x + 2, y + 10);
				break;
			default:
				g.fillRect(x + 1, y + 2, 10, 8);
			}
			g.dispose();
		}

		@Override
		public int getIconWidth() {
			return 12;
		}

		@Override
		public int getIconHeight() {
			return 12;
		}
	}
}

package net.talaatharb.gameengine.editor;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.Timer;

import io.github.andrewauclair.moderndocking.app.Docking;
import net.talaatharb.gameengine.graphics.SwingRenderer;
import net.talaatharb.gameengine.physics.Motion.Rect;
import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.components.BoxCollider;
import net.talaatharb.gameengine.scripting.GameScript;
import net.talaatharb.gameengine.scripting.ScenePlayer;
import net.talaatharb.gameengine.scripting.ScriptBehaviour;

/**
 * Shows the scene at an integer zoom. In edit mode entities can be picked,
 * dragged and nudged with the arrow keys; in play mode a copy of the scene
 * runs with its scripts.
 */
public class SceneViewPanel extends DockPanel implements EditorContext.Listener {
	private static final long serialVersionUID = 1L;
	private static final long STEP = 1_000_000_000L / 60;
	private static final Color SELECTION = new Color(0xffd34d);
	private static final Color COLLIDER = new Color(0x6fdc8c);

	private final EditorContext context;
	private final Viewport view = new Viewport();
	private final JButton playButton = new JButton();
	private final JLabel status = new JLabel();
	private final Timer timer = new Timer(1000 / 60, e -> tick());
	private final Set<GameScript> reportedErrors = new HashSet<>();
	private SwingRenderer renderer;

	private ScenePlayer player;
	private EditorGame game;
	private int playZoom;
	private long lastTick;
	private long accumulator;

	private Entity dragging;
	private double dragOffsetX;
	private double dragOffsetY;
	private boolean dragMoved;

	public SceneViewPanel(EditorContext context) {
		super("scene", "Scene");
		this.context = context;

		JToolBar toolbar = new JToolBar();
		toolbar.setFloatable(false);
		playButton.addActionListener(e -> togglePlay());
		toolbar.add(playButton);
		toolbar.add(Box.createHorizontalStrut(12));
		toolbar.add(status);
		add(toolbar, BorderLayout.NORTH);
		add(view, BorderLayout.CENTER);

		timer.setCoalesce(true);
		installEditControls();
		context.addListener(this);
		stateChanged();
	}

	@Override
	public boolean isClosable() {
		return false;
	}

	public boolean isPlaying() {
		return player != null;
	}

	public void togglePlay() {
		if (isPlaying()) {
			stop();
		} else {
			play();
		}
	}

	public void play() {
		if (isPlaying()) {
			return;
		}
		Scene scene = context.getScene();
		playZoom = zoom();
		game = new EditorGame(scene.getWidth(), scene.getHeight(), view, playZoom);
		try {
			player = new ScenePlayer(scene, game, ScenePlayer.projectScripts(context.getProject().getRoot()),
					ScenePlayer.projectPrefabs(context.getProject().getRoot()), sceneLoader(context));
			player.getScene().setPath(editedScenePath(context));
			reportedErrors.clear();
			player.start();
		} catch (RuntimeException e) {
			context.log("Could not start the scene: " + e);
			player = null;
			game.releaseInput();
			game = null;
			return;
		}
		context.log("Playing " + scene.getName());
		context.setPlaying(true);
		Docking.bringToFront(this);
		view.requestFocusInWindow();
		lastTick = System.nanoTime();
		accumulator = 0;
		timer.start();
	}

	public void stop() {
		if (!isPlaying()) {
			return;
		}
		timer.stop();
		game.stop();
		game.releaseInput();
		reportErrors();
		player = null;
		game = null;
		context.log("Stopped");
		context.setPlaying(false);
		view.repaint();
	}

	private void tick() {
		long now = System.nanoTime();
		accumulator = Math.min(accumulator + now - lastTick, STEP * 5);
		lastTick = now;
		try {
			while (accumulator >= STEP && game.isRunning()) {
				Scene before = player.getScene();
				player.update(STEP);
				accumulator -= STEP;
				if (player.getScene() != before) {
					context.log("Loaded scene " + player.getScene().getPath());
				}
			}
			reportErrors();
			if (!game.isRunning()) {
				context.log("The game stopped itself");
				stop();
				return;
			}
			player.render(renderer());
		} catch (RuntimeException e) {
			context.log("Scene error: " + e);
			stop();
			return;
		}
		view.repaint();
	}

	/** The project-relative path of the edited scene file, or null for unsaved scenes and prefabs. */
	static String editedScenePath(EditorContext context) {
		Path file = context.getScenePath();
		return file == null || context.isEditingPrefab() ? null : context.getProject().relativize(file);
	}

	/**
	 * Loads scenes from the project for {@code scene.load(...)}; the edited scene
	 * comes from the editor, so unsaved changes are played too.
	 */
	static Function<String, Scene> sceneLoader(EditorContext context) {
		Function<String, Scene> files = ScenePlayer.projectScenes(context.getProject().getRoot());
		Scene edited = context.getScene();
		String editedPath = editedScenePath(context);
		return path -> {
			if (path.equals(editedPath)) {
				Scene copy = edited.copy();
				copy.setPath(path);
				return copy;
			}
			return files.apply(path);
		};
	}

	private void reportErrors() {
		for (ScriptBehaviour behaviour : player.getBehaviours()) {
			GameScript script = behaviour.getScript();
			if (script.isFailed()) {
				if (reportedErrors.add(script)) {
					context.log("Script error in " + script.getName() + " (" + behaviour.getEntity()
							+ "): " + script.getLastError() + "\n  Fix and save the script to reload it.");
				}
			} else if (reportedErrors.remove(script)) {
				context.log("Reloaded " + script.getName());
			}
		}
	}

	private SwingRenderer renderer() {
		Scene scene = isPlaying() ? player.getScene() : context.getScene();
		if (renderer == null || renderer.getImage().getWidth() != scene.getWidth()
				|| renderer.getImage().getHeight() != scene.getHeight()) {
			renderer = new SwingRenderer(Math.max(1, scene.getWidth()), Math.max(1, scene.getHeight()));
		}
		return renderer;
	}

	private int zoom() {
		if (isPlaying()) {
			return playZoom;
		}
		Scene scene = context.getScene();
		int zoomX = view.getWidth() / Math.max(1, scene.getWidth());
		int zoomY = view.getHeight() / Math.max(1, scene.getHeight());
		return Math.max(1, Math.min(zoomX, zoomY));
	}

	// ---- edit mode -----------------------------------------------------------

	private void installEditControls() {
		view.setFocusable(true);
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				view.requestFocusInWindow();
				if (isPlaying()) {
					return;
				}
				double x = (double) e.getX() / zoom();
				double y = (double) e.getY() / zoom();
				Entity hit = context.getScene().entityAt(x, y);
				context.select(hit);
				dragging = hit;
				dragMoved = false;
				if (hit != null) {
					dragOffsetX = x - hit.worldX();
					dragOffsetY = y - hit.worldY();
				}
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				if (isPlaying() || dragging == null) {
					return;
				}
				double worldX = Math.round((double) e.getX() / zoom() - dragOffsetX);
				double worldY = Math.round((double) e.getY() / zoom() - dragOffsetY);
				if (worldX == dragging.worldX() && worldY == dragging.worldY()) {
					return;
				}
				if (!dragMoved) {
					context.checkpoint(null);
					dragMoved = true;
				}
				Entity parent = dragging.getParent();
				dragging.setX(worldX - parent.worldX());
				dragging.setY(worldY - parent.worldY());
				context.entityChanged(dragging);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				dragging = null;
			}
		};
		view.addMouseListener(mouse);
		view.addMouseMotionListener(mouse);

		nudge(KeyEvent.VK_LEFT, -1, 0);
		nudge(KeyEvent.VK_RIGHT, 1, 0);
		nudge(KeyEvent.VK_UP, 0, -1);
		nudge(KeyEvent.VK_DOWN, 0, 1);
	}

	private void nudge(int key, int dx, int dy) {
		String name = "nudge" + key;
		view.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key, 0), name);
		view.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				Entity selection = context.getSelection();
				if (isPlaying() || selection == null) {
					return;
				}
				context.checkpoint("nudge:" + System.identityHashCode(selection));
				selection.setX(selection.getX() + dx);
				selection.setY(selection.getY() + dy);
				context.entityChanged(selection);
			}
		});
	}

	// ---- listener ------------------------------------------------------------

	@Override
	public void sceneChanged() {
		if (isPlaying()) {
			stop();
		}
		view.repaint();
	}

	@Override
	public void selectionChanged(Entity selection) {
		view.repaint();
	}

	@Override
	public void entityChanged(Entity entity) {
		view.repaint();
	}

	@Override
	public void stateChanged() {
		playButton.setText(isPlaying() ? "\u25A0 Stop" : "\u25B6 Play");
		playButton.setToolTipText(isPlaying() ? "Stop playing (Ctrl+P)" : "Play the scene (Ctrl+P)");
		updateStatus();
	}

	private void updateStatus() {
		Scene scene = context.getScene();
		status.setText(String.format("%s   %dx%d @ %dx%s", scene.getName(), scene.getWidth(),
				scene.getHeight(), zoom(), isPlaying() ? "   \u25CF PLAYING" : ""));
		status.setForeground(isPlaying() ? new Color(0x6fdc8c) : null);
	}

	private final class Viewport extends JPanel {
		private static final long serialVersionUID = 1L;

		Viewport() {
			setBackground(new Color(0x1e1f22));
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			SwingRenderer target = renderer();
			if (!isPlaying()) {
				context.getScene().render(target);
			}
			int zoom = zoom();
			int width = target.getImage().getWidth() * zoom;
			int height = target.getImage().getHeight() * zoom;
			g.drawImage(target.getImage(), 0, 0, width, height, null);

			Graphics2D g2 = (Graphics2D) g.create();
			g2.setColor(isPlaying() ? new Color(0x6fdc8c) : new Color(0x55585e));
			g2.drawRect(0, 0, width, height);
			Entity selection = context.getSelection();
			if (!isPlaying() && selection != null && selection.isVisibleInHierarchy()) {
				Graphics2D outline = (Graphics2D) g2.create();
				outline.setColor(COLLIDER);
				for (BoxCollider collider : selection.getComponents(BoxCollider.class)) {
					Rect r = collider.isEnabled() ? collider.worldRect() : null;
					if (r != null) {
						outline.drawRect((int) Math.floor(r.x()) * zoom, (int) Math.floor(r.y()) * zoom,
								Math.max(1, (int) Math.round(r.width()) * zoom - 1),
								Math.max(1, (int) Math.round(r.height()) * zoom - 1));
					}
				}
				outline.dispose();
			}
			if (!isPlaying() && selection != null) {
				Rect bounds = selection.localBounds();
				double bx = bounds == null ? 0 : bounds.x(), by = bounds == null ? 0 : bounds.y();
				int x = (int) Math.floor(selection.worldX() + bx) * zoom;
				int y = (int) Math.floor(selection.worldY() + by) * zoom;
				int w = Math.max(1, (bounds == null ? 0 : (int) Math.round(bounds.width())) * zoom);
				int h = Math.max(1, (bounds == null ? 0 : (int) Math.round(bounds.height())) * zoom);
				g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f,
						new float[] { 4f, 3f }, 0f));
				g2.setColor(SELECTION);
				g2.drawRect(x - 1, y - 1, w + 1, h + 1);
			}
			g2.dispose();
			updateStatus();
		}
	}
}

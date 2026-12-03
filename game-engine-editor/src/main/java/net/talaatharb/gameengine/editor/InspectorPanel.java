package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import net.talaatharb.gameengine.scene.Entity;
import net.talaatharb.gameengine.scene.Scene;
import net.talaatharb.gameengine.scene.Shape;

/** Edits the selected entity, or the scene settings when nothing is selected. */
public class InspectorPanel extends DockPanel implements EditorContext.Listener {
	private static final long serialVersionUID = 1L;
	private static final String NO_SCRIPT = "(none)";

	private final EditorContext context;
	private final CardLayout cards = new CardLayout();
	private final JPanel content = new WidthTrackingPanel(cards);
	private final JLabel header = new JLabel();

	private final JTextField name = new JTextField();
	private final JTextField tag = new JTextField();
	private final JSpinner x = doubleSpinner();
	private final JSpinner y = doubleSpinner();
	private final JSpinner width = intSpinner(0, 4096);
	private final JSpinner height = intSpinner(0, 4096);
	private final JComboBox<Shape> shape = new JComboBox<>(Shape.values());
	private final ColorButton color = new ColorButton("Entity color");
	private final JTextArea text = new JTextArea(3, 10);
	private final JSpinner textScale = intSpinner(1, 16);
	private final JCheckBox visible = new JCheckBox("Visible");
	private final JComboBox<String> script = new JComboBox<>();
	private final ComponentsPanel components;

	private final JTextField sceneName = new JTextField();
	private final JSpinner sceneWidth = intSpinner(1, 4096);
	private final JSpinner sceneHeight = intSpinner(1, 4096);
	private final ColorButton background = new ColorButton("Background color");

	/** True while fields are being filled from the model. */
	private boolean updating;
	/** True while a field change is being written to the model. */
	private boolean applying;

	public InspectorPanel(EditorContext context) {
		super("inspector", "Inspector");
		this.context = context;
		this.components = new ComponentsPanel(context, this::apply);

		header.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		header.setFont(header.getFont().deriveFont(java.awt.Font.BOLD));
		add(header, BorderLayout.NORTH);
		content.add(top(entityForm()), "entity");
		content.add(top(sceneForm()), "scene");
		add(new JScrollPane(content), BorderLayout.CENTER);

		context.addListener(this);
		selectionChanged(context.getSelection());
	}

	@Override
	public boolean isWrappableInScrollpane() {
		return false;
	}

	private JPanel entityForm() {
		Form form = new Form();
		form.row("Name", name);
		tag.setToolTipText("Groups entities for scripts, e.g. other.tag == 'enemy' or scene.tagged('enemy')");
		form.row("Tag", tag);
		form.row("X", x);
		form.row("Y", y);
		form.row("Width", width);
		form.row("Height", height);
		form.row("Shape", shape);
		form.row("Color", color);
		JScrollPane textScroll = new JScrollPane(text);
		form.row("Text", textScroll);
		form.row("Text scale", textScale);
		form.row("", visible);
		JPanel scriptButtons = new JPanel(new java.awt.GridLayout(1, 2, 4, 0));
		JButton edit = new JButton("Edit Script");
		edit.setToolTipText("Open the script in the code editor");
		edit.addActionListener(e -> {
			Entity entity = context.getSelection();
			if (entity != null && entity.getScript() != null) {
				context.openScript(entity.getScript());
			}
		});
		JButton create = new JButton("New Script\u2026");
		create.setToolTipText("Create a script and attach it");
		create.addActionListener(e -> newScript());
		scriptButtons.add(edit);
		scriptButtons.add(create);
		script.setPrototypeDisplayValue("scripts/player.groovy");
		form.row("Script", script);
		form.row("", scriptButtons);
		form.wide(components);

		onText(name, () -> apply("name", e -> e.setName(name.getText())));
		onText(tag, () -> apply("tag", e -> e.setTag(tag.getText())));
		onNumber(x, "x", e -> e.setX(((Number) x.getValue()).doubleValue()));
		onNumber(y, "y", e -> e.setY(((Number) y.getValue()).doubleValue()));
		onNumber(width, "width", e -> e.setWidth((Integer) width.getValue()));
		onNumber(height, "height", e -> e.setHeight((Integer) height.getValue()));
		shape.addActionListener(ev -> apply("shape", e -> {
			e.setShape((Shape) shape.getSelectedItem());
			updateEnabledFields();
		}));
		color.onPick(rgb -> apply("color", e -> e.setColor(rgb)));
		onText(text, () -> apply("text", e -> e.setText(text.getText())));
		onNumber(textScale, "textScale", e -> e.setTextScale((Integer) textScale.getValue()));
		visible.addActionListener(ev -> apply("visible", e -> e.setVisible(visible.isSelected())));
		script.addActionListener(ev -> apply("script", e -> {
			Object value = script.getSelectedItem();
			e.setScript(value == null || NO_SCRIPT.equals(value) ? null : value.toString());
		}));
		return form.panel;
	}

	private JPanel sceneForm() {
		Form form = new Form();
		form.row("Name", sceneName);
		form.row("Width", sceneWidth);
		form.row("Height", sceneHeight);
		form.row("Background", background);
		JLabel hint = new JLabel("<html><i>Select an entity in the hierarchy or scene view to edit it."
				+ "</i></html>");
		hint.setForeground(Color.GRAY);
		form.row("", hint);

		onText(sceneName, () -> applyScene("sceneName", s -> s.setName(sceneName.getText())));
		onSceneNumber(sceneWidth, "sceneWidth", s -> s.setWidth((Integer) sceneWidth.getValue()));
		onSceneNumber(sceneHeight, "sceneHeight", s -> s.setHeight((Integer) sceneHeight.getValue()));
		background.onPick(rgb -> applyScene("background", s -> s.setBackground(rgb)));
		return form.panel;
	}

	private void newScript() {
		Entity entity = context.getSelection();
		if (entity == null) {
			return;
		}
		String suggestion = entity.getName().replaceAll("[^A-Za-z0-9_]", "").toLowerCase();
		String scriptName = JOptionPane.showInputDialog(this, "Script name", suggestion);
		if (scriptName == null || scriptName.isBlank()) {
			return;
		}
		try {
			Path file = context.getProject().createScript(scriptName.trim());
			context.log("Created " + context.getProject().relativize(file));
			context.filesChanged();
			String relative = context.getProject().relativize(file);
			context.checkpoint(null);
			entity.setScript(relative);
			context.entityChanged(entity);
			refresh();
			context.openScript(relative);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, e.getMessage(), "New script", JOptionPane.ERROR_MESSAGE);
		}
	}

	// ---- change plumbing -----------------------------------------------------

	private static void onText(JTextComponent field, Runnable changed) {
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				changed.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				changed.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				changed.run();
			}
		});
	}

	private void onNumber(JSpinner spinner, String key, Consumer<Entity> setter) {
		spinner.addChangeListener(e -> apply(key, setter));
	}

	private void onSceneNumber(JSpinner spinner, String key, Consumer<Scene> setter) {
		spinner.addChangeListener(e -> applyScene(key, setter));
	}

	private void apply(String key, Consumer<Entity> setter) {
		Entity entity = context.getSelection();
		if (updating || entity == null) {
			return;
		}
		context.checkpoint(key + ":" + System.identityHashCode(entity));
		applying = true;
		try {
			setter.accept(entity);
			context.entityChanged(entity);
		} finally {
			applying = false;
		}
	}

	private void applyScene(String key, Consumer<Scene> setter) {
		if (updating) {
			return;
		}
		context.checkpoint("scene:" + key);
		applying = true;
		try {
			setter.accept(context.getScene());
			context.entityChanged(null);
		} finally {
			applying = false;
		}
	}

	// ---- listener ------------------------------------------------------------

	@Override
	public void sceneChanged() {
		refresh();
	}

	@Override
	public void selectionChanged(Entity selection) {
		refresh();
	}

	@Override
	public void entityChanged(Entity entity) {
		Entity selection = context.getSelection();
		if (applying) {
			if (selection != null) {
				header.setText("Entity: " + selection.getName());
			}
		} else if (entity == null || entity == selection) {
			refresh();
		}
	}

	@Override
	public void stateChanged() {
		setEnabledDeep(content, !context.isPlaying());
		if (!context.isPlaying()) {
			updateEnabledFields();
		}
	}

	@Override
	public void filesChanged() {
		refresh();
		components.reload(context.getSelection());
	}

	private void refresh() {
		updating = true;
		try {
			Entity entity = context.getSelection();
			if (entity == null) {
				Scene scene = context.getScene();
				header.setText("Scene");
				setIfChanged(sceneName, scene.getName());
				sceneWidth.setValue(scene.getWidth());
				sceneHeight.setValue(scene.getHeight());
				background.setRgb(scene.getBackground());
				cards.show(content, "scene");
			} else {
				header.setText("Entity: " + entity.getName());
				setIfChanged(name, entity.getName());
		setIfChanged(tag, entity.getTag());
				x.setValue(entity.getX());
				y.setValue(entity.getY());
				width.setValue(entity.getWidth());
				height.setValue(entity.getHeight());
				shape.setSelectedItem(entity.getShape());
				color.setRgb(entity.getColor());
				setIfChanged(text, entity.getText() == null ? "" : entity.getText());
				textScale.setValue(Math.max(1, entity.getTextScale()));
				visible.setSelected(entity.isVisible());
				refreshScripts(entity.getScript());
				components.show(entity);
				updateEnabledFields();
				cards.show(content, "entity");
			}
		} finally {
			updating = false;
		}
	}

	private void refreshScripts(String selected) {
		script.removeAllItems();
		script.addItem(NO_SCRIPT);
		try {
			context.getProject().scripts().forEach(script::addItem);
		} catch (IOException e) {
			context.log("Could not list scripts: " + e.getMessage());
		}
		if (selected != null && ((javax.swing.DefaultComboBoxModel<String>) script.getModel())
				.getIndexOf(selected) < 0) {
			script.addItem(selected);
		}
		script.setSelectedItem(selected == null ? NO_SCRIPT : selected);
	}

	private void updateEnabledFields() {
		boolean isText = shape.getSelectedItem() == Shape.TEXT;
		boolean drawsShape = shape.getSelectedItem() != Shape.NONE;
		boolean editable = !context.isPlaying();
		text.setEnabled(editable && isText);
		textScale.setEnabled(editable && isText);
		color.setEnabled(editable && drawsShape);
		width.setEnabled(editable && !isText);
		height.setEnabled(editable && !isText);
	}

	private static void setIfChanged(JTextComponent field, String value) {
		if (!field.getText().equals(value)) {
			field.setText(value);
		}
	}

	static void setEnabledDeep(Container container, boolean enabled) {
		for (Component component : container.getComponents()) {
			component.setEnabled(enabled);
			if (component instanceof Container) {
				setEnabledDeep((Container) component, enabled);
			}
		}
	}

	// ---- widgets -------------------------------------------------------------

	private static JSpinner doubleSpinner() {
		JSpinner spinner = new JSpinner(new SpinnerNumberModel(0.0, -100_000.0, 100_000.0, 1.0));
		spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.##"));
		((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(5);
		return spinner;
	}

	private static JSpinner intSpinner(int min, int max) {
		JSpinner spinner = new JSpinner(new SpinnerNumberModel(min, min, max, 1));
		((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(5);
		return spinner;
	}

	private static JPanel top(JComponent form) {
		JPanel wrapper = new JPanel(new BorderLayout());
		wrapper.add(form, BorderLayout.NORTH);
		return wrapper;
	}

	/** Fits the form to the panel width; only vertical scrolling is needed. */
	private static final class WidthTrackingPanel extends JPanel implements javax.swing.Scrollable {
		private static final long serialVersionUID = 1L;

		WidthTrackingPanel(java.awt.LayoutManager layout) {
			super(layout);
		}

		@Override
		public java.awt.Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	private static final class Form {
		private final JPanel panel = new JPanel(new GridBagLayout());
		private int row;

		Form() {
			panel.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
		}

		void row(String label, JComponent field) {
			GridBagConstraints c = new GridBagConstraints();
			c.gridy = row++;
			c.insets = new Insets(3, 0, 3, 8);
			c.anchor = GridBagConstraints.WEST;
			panel.add(new JLabel(label), c);
			c.gridx = 1;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(3, 0, 3, 0);
			panel.add(field, c);
		}

		/** A row spanning both columns. */
		void wide(JComponent field) {
			GridBagConstraints c = new GridBagConstraints();
			c.gridy = row++;
			c.gridwidth = 2;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(3, 0, 3, 0);
			panel.add(field, c);
		}
	}

	static final class ColorButton extends JButton {
		private static final long serialVersionUID = 1L;
		private int rgb;

		ColorButton(String title) {
			setHorizontalAlignment(LEFT);
			setIcon(new Icon() {
				@Override
				public void paintIcon(Component c, Graphics g, int ix, int iy) {
					g.setColor(new Color(rgb));
					g.fillRect(ix, iy, 28, 14);
					g.setColor(Color.DARK_GRAY);
					g.drawRect(ix, iy, 27, 13);
				}

				@Override
				public int getIconWidth() {
					return 28;
				}

				@Override
				public int getIconHeight() {
					return 14;
				}
			});
			putClientProperty("title", title);
		}

		void setRgb(int rgb) {
			this.rgb = rgb & 0xffffff;
			setText(String.format("#%06x", this.rgb));
			repaint();
		}

		void onPick(IntConsumer listener) {
			IntSupplier current = () -> rgb;
			addActionListener(e -> {
				Color picked = JColorChooser.showDialog(this, (String) getClientProperty("title"),
						new Color(current.getAsInt()));
				if (picked != null) {
					setRgb(picked.getRGB());
					listener.accept(rgb);
				}
			});
		}
	}
}

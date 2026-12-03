package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import net.talaatharb.gameengine.scene.Component;
import net.talaatharb.gameengine.scene.ComponentProperty;
import net.talaatharb.gameengine.scene.ComponentTypes;
import net.talaatharb.gameengine.scene.Entity;

/**
 * The inspector's component list: one titled section per component with
 * fields generated from its {@link ComponentProperty properties}, plus an
 * "Add Component" menu.
 */
class ComponentsPanel extends JPanel {
	private static final long serialVersionUID = 1L;
	private static final String NONE = "(none)";

	private final EditorContext context;
	/** Writes a field change through the inspector so it is undoable: (undo key, setter). */
	private final BiConsumer<String, Consumer<Entity>> apply;
	private final JPanel list = new JPanel();
	private final JButton add = new JButton("Add Component \u25BE");
	private final List<Runnable> refreshers = new ArrayList<>();

	private Entity shown;
	private List<Component> shownComponents = List.of();
	private boolean updating;

	ComponentsPanel(EditorContext context, BiConsumer<String, Consumer<Entity>> apply) {
		super(new BorderLayout(0, 6));
		this.context = context;
		this.apply = apply;
		list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
		add(list, BorderLayout.CENTER);
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
		buttons.add(add);
		add(buttons, BorderLayout.SOUTH);
		add.addActionListener(e -> showAddMenu());
	}

	/** Shows the entity's components, rebuilding only when the component list changed. */
	void show(Entity entity) {
		List<Component> components = entity == null ? List.of() : List.copyOf(entity.getComponents());
		if (entity != shown || !sameComponents(components)) {
			rebuild(entity, components);
		} else {
			updating = true;
			try {
				refreshers.forEach(Runnable::run);
			} finally {
				updating = false;
			}
		}
	}

	/** Rebuilds all sections, e.g. after project files changed. */
	void reload(Entity entity) {
		shown = null;
		show(entity);
	}

	private boolean sameComponents(List<Component> components) {
		if (components.size() != shownComponents.size()) {
			return false;
		}
		for (int i = 0; i < components.size(); i++) {
			if (components.get(i) != shownComponents.get(i)) {
				return false;
			}
		}
		return true;
	}

	private void rebuild(Entity entity, List<Component> components) {
		shown = entity;
		shownComponents = components;
		refreshers.clear();
		list.removeAll();
		updating = true;
		try {
			for (Component component : components) {
				list.add(section(entity, component));
				list.add(Box.createVerticalStrut(6));
			}
		} finally {
			updating = false;
		}
		InspectorPanel.setEnabledDeep(this, !context.isPlaying());
		revalidate();
		repaint();
	}

	private JPanel section(Entity entity, Component component) {
		JPanel section = new JPanel(new BorderLayout());
		section.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createTitledBorder(component.getType()),
				BorderFactory.createEmptyBorder(0, 4, 4, 4)));

		JPanel header = new JPanel(new BorderLayout());
		JCheckBox enabled = new JCheckBox("Enabled", component.isEnabled());
		enabled.addActionListener(e -> change(component, "enabled", () -> component.setEnabled(enabled.isSelected())));
		refreshers.add(() -> enabled.setSelected(component.isEnabled()));
		header.add(enabled, BorderLayout.WEST);
		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
		actions.add(smallButton("\u2191", "Move up", () -> move(entity, component, -1)));
		actions.add(smallButton("\u2193", "Move down", () -> move(entity, component, 1)));
		actions.add(smallButton("\u2715", "Remove component", () -> remove(entity, component)));
		header.add(actions, BorderLayout.EAST);
		section.add(header, BorderLayout.NORTH);

		JPanel fields = new JPanel(new GridBagLayout());
		int row = 0;
		for (ComponentProperty property : component.properties()) {
			GridBagConstraints c = new GridBagConstraints();
			c.gridy = row++;
			c.insets = new Insets(2, 0, 2, 8);
			c.anchor = GridBagConstraints.WEST;
			fields.add(new JLabel(label(property.getName())), c);
			c.gridx = 1;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			c.insets = new Insets(2, 0, 2, 0);
			fields.add(field(component, property), c);
		}
		section.add(fields, BorderLayout.CENTER);
		return section;
	}

	private JComponent field(Component component, ComponentProperty property) {
		switch (property.getKind()) {
		case INT: {
			JSpinner spinner = new JSpinner(new SpinnerNumberModel((int) (Integer) property.get(), property.getMin(),
					property.getMax(), 1));
			((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(5);
			spinner.addChangeListener(e -> change(component, property, spinner.getValue()));
			refreshers.add(() -> spinner.setValue(property.get()));
			return spinner;
		}
		case DOUBLE: {
			JSpinner spinner = new JSpinner(new SpinnerNumberModel((double) (Double) property.get(), -100_000.0,
					100_000.0, 1.0));
			spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.##"));
			((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(5);
			spinner.addChangeListener(e -> change(component, property, spinner.getValue()));
			refreshers.add(() -> spinner.setValue(property.get()));
			return spinner;
		}
		case BOOLEAN: {
			JCheckBox box = new JCheckBox();
			box.setSelected((Boolean) property.get());
			box.addActionListener(e -> change(component, property, box.isSelected()));
			refreshers.add(() -> box.setSelected((Boolean) property.get()));
			return box;
		}
		case COLOR: {
			InspectorPanel.ColorButton button = new InspectorPanel.ColorButton(label(property.getName()));
			button.setRgb((Integer) property.get());
			button.onPick(rgb -> change(component, property, rgb));
			refreshers.add(() -> button.setRgb((Integer) property.get()));
			return button;
		}
		case CHOICE: {
			JComboBox<String> combo = new JComboBox<>(property.getChoices().toArray(new String[0]));
			combo.setSelectedItem(property.get());
			combo.addActionListener(e -> change(component, property, combo.getSelectedItem()));
			refreshers.add(() -> combo.setSelectedItem(property.get()));
			return combo;
		}
		case IMAGE:
		case SCRIPT:
			return fileField(component, property);
		case TEXT: {
			JTextArea area = new JTextArea((String) property.get(), 3, 10);
			onText(area, () -> change(component, property, area.getText()));
			refreshers.add(() -> setIfChanged(area, (String) property.get()));
			return new JScrollPane(area);
		}
		default: {
			JTextField text = new JTextField((String) property.get());
			onText(text, () -> change(component, property, text.getText()));
			refreshers.add(() -> setIfChanged(text, (String) property.get()));
			return text;
		}
		}
	}

	/** A combo of project images or scripts; scripts also get an edit button. */
	private JComponent fileField(Component component, ComponentProperty property) {
		boolean image = property.getKind() == ComponentProperty.Kind.IMAGE;
		JComboBox<String> combo = new JComboBox<>();
		combo.setPrototypeDisplayValue("sprites/player.png");
		combo.addItem(NONE);
		try {
			(image ? context.getProject().images() : context.getProject().scripts()).forEach(combo::addItem);
		} catch (IOException e) {
			context.log("Could not list project files: " + e.getMessage());
		}
		Runnable select = () -> {
			String current = (String) property.get();
			if (!current.isEmpty() && ((javax.swing.DefaultComboBoxModel<String>) combo.getModel())
					.getIndexOf(current) < 0) {
				combo.addItem(current);
			}
			combo.setSelectedItem(current.isEmpty() ? NONE : current);
		};
		select.run();
		combo.addActionListener(e -> {
			Object value = combo.getSelectedItem();
			if (value != null) {
				change(component, property, NONE.equals(value) ? "" : value.toString());
			}
		});
		refreshers.add(select);
		if (image) {
			return combo;
		}
		JPanel panel = new JPanel(new BorderLayout(4, 0));
		panel.add(combo, BorderLayout.CENTER);
		panel.add(smallButton("Edit", "Open the script in the code editor", () -> {
			String path = (String) property.get();
			if (!path.isEmpty()) {
				context.openScript(path);
			}
		}), BorderLayout.EAST);
		return panel;
	}

	// ---- changes -------------------------------------------------------------

	private void change(Component component, ComponentProperty property, Object value) {
		change(component, property.getName(), () -> property.set(value));
	}

	private void change(Component component, String key, Runnable setter) {
		if (updating) {
			return;
		}
		apply.accept("comp:" + System.identityHashCode(component) + ":" + key, entity -> setter.run());
	}

	private void showAddMenu() {
		Entity entity = context.getSelection();
		if (entity == null) {
			return;
		}
		JPopupMenu menu = new JPopupMenu();
		for (String type : ComponentTypes.names()) {
			JMenuItem item = new JMenuItem(label(type));
			item.addActionListener(e -> addComponent(entity, type));
			menu.add(item);
		}
		menu.show(add, 0, add.getHeight());
	}

	/** Adds a component and any required companions the entity is missing. */
	void addComponent(Entity entity, String type) {
		context.checkpoint(null);
		Component component = ComponentTypes.create(type);
		for (String required : component.requiredTypes()) {
			boolean present = entity.getComponents().stream().anyMatch(c -> c.getType().equals(required));
			if (!present) {
				entity.addComponent(ComponentTypes.create(required));
			}
		}
		entity.addComponent(component);
		structuralChange(entity);
	}

	private void remove(Entity entity, Component component) {
		context.checkpoint(null);
		entity.removeComponent(component);
		structuralChange(entity);
	}

	private void move(Entity entity, Component component, int offset) {
		int index = entity.getComponents().indexOf(component) + offset;
		if (index < 0 || index >= entity.getComponents().size()) {
			return;
		}
		context.checkpoint(null);
		entity.removeComponent(component);
		entity.addComponent(index, component);
		structuralChange(entity);
	}

	private void structuralChange(Entity entity) {
		context.entityChanged(entity);
		show(entity);
	}

	// ---- helpers -------------------------------------------------------------

	/** "cellWidth" -> "Cell width", "SpriteRenderer" -> "Sprite renderer". */
	static String label(String name) {
		String spaced = name.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase();
		return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
	}

	private static JButton smallButton(String text, String tooltip, Runnable action) {
		JButton button = new JButton(text);
		button.setToolTipText(tooltip);
		button.setMargin(new Insets(0, 4, 0, 4));
		button.addActionListener(e -> action.run());
		return button;
	}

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

	private static void setIfChanged(JTextComponent field, String value) {
		if (!field.getText().equals(value)) {
			field.setText(value);
		}
	}
}

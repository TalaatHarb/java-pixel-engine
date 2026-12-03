package net.talaatharb.gameengine.editor;

import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/** Asks for the release settings before building a project. */
final class BuildDialog {
	private final JTextField title = new JTextField(20);
	private final JTextField version = new JTextField(8);
	private final JComboBox<String> mainScene = new JComboBox<>();
	private final JSpinner scale = new JSpinner(new SpinnerNumberModel(3, 1, 16, 1));
	private final JCheckBox installEngine = new JCheckBox("Install engine libraries from source first");
	private final JCheckBox offline = new JCheckBox("Offline Maven build");

	private BuildDialog() {
	}

	/** Shows the dialog; returns null if cancelled. Fills and saves {@code settings} on success. */
	static Options show(Component parent, Project project, BuildSettings settings) throws IOException {
		BuildDialog dialog = new BuildDialog();
		return dialog.ask(parent, project, settings);
	}

	static final class Options {
		final boolean installEngine;
		final boolean offline;

		Options(boolean installEngine, boolean offline) {
			this.installEngine = installEngine;
			this.offline = offline;
		}
	}

	private Options ask(Component parent, Project project, BuildSettings settings) throws IOException {
		title.setText(settings.getTitle());
		version.setText(settings.getVersion());
		List<String> scenes = project.scenes().stream().map(project::relativize).collect(Collectors.toList());
		scenes.forEach(mainScene::addItem);
		mainScene.setSelectedItem(settings.getMainScene());
		scale.setValue(settings.getScale());
		boolean installed = GameBuilder.engineInstalled();
		installEngine.setSelected(!installed && GameBuilder.canInstallEngine());
		installEngine.setEnabled(GameBuilder.canInstallEngine());
		installEngine.setToolTipText(installed ? "Reinstall to pick up engine changes"
				: "The engine libraries are not in the local Maven repository yet");

		JPanel form = new JPanel(new GridBagLayout());
		int row = 0;
		row = add(form, row, "Game title", title);
		row = add(form, row, "Version", version);
		row = add(form, row, "Main scene", mainScene);
		row = add(form, row, "Window scale", scale);
		row = add(form, row, null, installEngine);
		row = add(form, row, null, offline);
		Path output = project.getRoot().resolve("build").resolve("release");
		add(form, row, null, new JLabel("<html>Creates a portable app folder with its own Java runtime<br>"
				+ "and zips it to " + output + "</html>"));

		while (true) {
			int choice = JOptionPane.showConfirmDialog(parent, form, "Build Project", JOptionPane.OK_CANCEL_OPTION,
					JOptionPane.PLAIN_MESSAGE);
			if (choice != JOptionPane.OK_OPTION) {
				return null;
			}
			settings.setTitle(title.getText().trim());
			settings.setVersion(version.getText().trim());
			settings.setMainScene((String) mainScene.getSelectedItem());
			settings.setScale((Integer) scale.getValue());
			try {
				settings.validate(project);
				settings.save(project);
				return new Options(installEngine.isSelected(), offline.isSelected());
			} catch (IOException e) {
				JOptionPane.showMessageDialog(parent, e.getMessage(), "Build Project", JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	private static int add(JPanel form, int row, String label, JComponent field) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridy = row;
		c.insets = new Insets(3, 3, 3, 3);
		c.anchor = GridBagConstraints.WEST;
		if (label != null) {
			c.gridx = 0;
			form.add(new JLabel(label), c);
			c.gridx = 1;
		} else {
			c.gridx = 0;
			c.gridwidth = 2;
		}
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		form.add(field, c);
		return row + 1;
	}
}

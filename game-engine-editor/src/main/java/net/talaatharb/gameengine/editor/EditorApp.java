package net.talaatharb.gameengine.editor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatDarkLaf;

/**
 * Starts the editor. Usage: {@code EditorApp [projectDir]}; without an
 * argument the bundled sample project is used when it can be found.
 */
public final class EditorApp {

	private EditorApp() {
	}

	public static void main(String[] args) {
		ConsoleRedirect.install();
		SwingUtilities.invokeLater(() -> {
			FlatDarkLaf.setup();
			Path dir = projectDir(args);
			if (dir == null) {
				System.exit(0);
			}
			try {
				new EditorFrame(new Project(dir)).setVisible(true);
			} catch (IOException e) {
				JOptionPane.showMessageDialog(null, e.getMessage(), "Pixel Editor",
						JOptionPane.ERROR_MESSAGE);
				System.exit(1);
			}
		});
	}

	private static Path projectDir(String[] args) {
		if (args.length > 0) {
			return Path.of(args[0]);
		}
		for (String candidate : new String[] { "sample-project", "game-engine-editor/sample-project" }) {
			if (Files.isDirectory(Path.of(candidate, "scenes"))) {
				return Path.of(candidate);
			}
		}
		// The packaged editor ships a sample project; edit a copy in the user's home.
		String bundled = System.getProperty("pixel.sample.project");
		if (bundled != null && Files.isDirectory(Path.of(bundled, "scenes"))) {
			Path copy = Path.of(System.getProperty("user.home"), "PixelEditor", "sample-project");
			try {
				if (!Files.exists(copy)) {
					GameBuilder.copyTree(Path.of(bundled), copy);
				}
				return copy;
			} catch (IOException e) {
				System.err.println("Could not copy the sample project: " + e.getMessage());
			}
		}
		JFileChooser chooser = new JFileChooser(Path.of("").toAbsolutePath().toFile());
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		chooser.setDialogTitle("Choose or create a project folder");
		return chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION
				? chooser.getSelectedFile().toPath()
				: null;
	}
}

package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import lombok.Getter;

/** A Groovy code editor tab with line numbers, highlighting and folding. */
public class ScriptEditorPanel extends DockPanel {
	private static final long serialVersionUID = 1L;

	@Getter
	private final Path file;
	private final EditorContext context;
	private final RSyntaxTextArea area = new RSyntaxTextArea(25, 80);
	private final JLabel caret = new JLabel();
	@Getter
	private boolean dirty;

	public ScriptEditorPanel(EditorContext context, Path file) {
		super("script:" + file.toAbsolutePath().normalize(), file.getFileName().toString());
		this.context = context;
		this.file = file;

		area.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_GROOVY);
		area.setCodeFoldingEnabled(true);
		area.setAntiAliasingEnabled(true);
		area.setTabSize(4);
		applyDarkTheme();
		RTextScrollPane scroll = new RTextScrollPane(area);
		scroll.setLineNumbersEnabled(true);
		scroll.setFoldIndicatorEnabled(true);

		JToolBar toolbar = new JToolBar();
		toolbar.setFloatable(false);
		JButton save = new JButton("Save");
		save.setToolTipText("Save (Ctrl+S); a running scene reloads the script");
		save.addActionListener(e -> save());
		JButton revert = new JButton("Revert");
		revert.setToolTipText("Reload the file from disk");
		revert.addActionListener(e -> load());
		toolbar.add(save);
		toolbar.add(revert);
		toolbar.addSeparator();
		toolbar.add(new JLabel(context.getProject().relativize(file)));
		toolbar.add(javax.swing.Box.createHorizontalGlue());
		toolbar.add(caret);
		add(toolbar, BorderLayout.NORTH);
		add(scroll, BorderLayout.CENTER);

		area.getInputMap(JComponent.WHEN_FOCUSED)
				.put(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), "save-script");
		area.getActionMap().put("save-script", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				save();
			}
		});
		area.addCaretListener(e -> caret.setText(String.format("Ln %d, Col %d  ",
				area.getCaretLineNumber() + 1, area.getCaretOffsetFromLineStart() + 1)));
		load();
		area.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				setDirty(true);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				setDirty(true);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// Attribute changes (highlighting) do not modify the text.
			}
		});
	}

	private void applyDarkTheme() {
		try (InputStream in = getClass()
				.getResourceAsStream("/org/fife/ui/rsyntaxtextarea/themes/dark.xml")) {
			if (in != null) {
				Theme.load(in).apply(area);
			}
		} catch (IOException e) {
			context.log("Could not load the editor theme: " + e.getMessage());
		}
	}

	public String getText() {
		return area.getText();
	}

	public void load() {
		try {
			area.setText(Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "");
			area.setCaretPosition(0);
			area.discardAllEdits();
			setDirty(false);
		} catch (IOException e) {
			context.log("Could not read " + file + ": " + e.getMessage());
		}
	}

	public boolean save() {
		try {
			Files.writeString(file, area.getText(), StandardCharsets.UTF_8);
			setDirty(false);
			context.log("Saved " + context.getProject().relativize(file));
			return true;
		} catch (IOException e) {
			context.log("Could not save " + file + ": " + e.getMessage());
			return false;
		}
	}

	public void focusEditor() {
		area.requestFocusInWindow();
	}

	private void setDirty(boolean dirty) {
		if (this.dirty != dirty) {
			this.dirty = dirty;
			setTabText(file.getFileName() + (dirty ? " *" : ""));
		}
	}

	/** Asks to save unsaved changes; returns false if the user cancelled. */
	public boolean confirmClose() {
		if (!dirty) {
			return true;
		}
		int choice = JOptionPane.showConfirmDialog(this,
				"Save changes to " + file.getFileName() + "?", "Unsaved script",
				JOptionPane.YES_NO_CANCEL_OPTION);
		if (choice == JOptionPane.YES_OPTION) {
			return save();
		}
		if (choice == JOptionPane.NO_OPTION) {
			load();
			return true;
		}
		return false;
	}

	@Override
	public boolean requestClose() {
		return confirmClose();
	}
}

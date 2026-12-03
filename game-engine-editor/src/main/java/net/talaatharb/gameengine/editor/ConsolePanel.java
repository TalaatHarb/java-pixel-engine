package net.talaatharb.gameengine.editor;

import java.awt.BorderLayout;
import java.awt.Font;

import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;

/** Shows editor messages, script output and errors. */
public class ConsolePanel extends DockPanel {
	private static final long serialVersionUID = 1L;
	private static final int MAX_CHARS = 200_000;

	private final JTextArea text = new JTextArea();

	public ConsolePanel(EditorContext context) {
		super("console", "Console");
		text.setEditable(false);
		text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
		JToolBar toolbar = new JToolBar();
		toolbar.setFloatable(false);
		JButton clear = new JButton("Clear");
		clear.addActionListener(e -> text.setText(""));
		toolbar.add(clear);
		add(toolbar, BorderLayout.NORTH);
		add(new JScrollPane(text), BorderLayout.CENTER);
		context.addLogSink(this::append);
	}

	public void append(String message) {
		if (!SwingUtilities.isEventDispatchThread()) {
			SwingUtilities.invokeLater(() -> append(message));
			return;
		}
		text.append(message.endsWith("\n") ? message : message + "\n");
		int excess = text.getDocument().getLength() - MAX_CHARS;
		if (excess > 0) {
			text.replaceRange("", 0, excess);
		}
		text.setCaretPosition(text.getDocument().getLength());
	}
}

package net.talaatharb.gameengine.input;

import java.awt.Component;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;

public class AWTKeyboard extends Keyboard implements KeyListener, FocusListener {

	private Component parentComponent;

	public AWTKeyboard(final Component parentComponent) {
		super();
		this.parentComponent = parentComponent;
		parentComponent.addKeyListener(this);
		parentComponent.addFocusListener(this);
	}

	@Override
	public void keyPressed(KeyEvent e) {
		setKeyDown(e.getKeyCode(), true);

	}

	@Override
	public void keyReleased(KeyEvent e) {
		setKeyDown(e.getKeyCode(), false);
	}

	@Override
	public void keyTyped(KeyEvent e) {
		// nothing to happen for key typed events
	}

	@Override
	public void release() {
		this.parentComponent.removeKeyListener(this);
		this.parentComponent.removeFocusListener(this);
		clearKeys();
	}

	@Override
	public void focusLost(FocusEvent e) {
		clearKeys();
	}

	@Override
	public void focusGained(FocusEvent e) {
	}
}

package net.talaatharb.gameengine.input;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;

public class AWTMouse extends Mouse
		implements
			MouseListener,
			MouseMotionListener,
			FocusListener {

	private Component parentComponent;

	public AWTMouse(final Component parentComponent, final int scale) {
		super(scale);
		this.parentComponent = parentComponent;
		this.parentComponent.addMouseListener(this);
		this.parentComponent.addMouseMotionListener(this);
		this.parentComponent.addFocusListener(this);
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		// Unused
	}

	@Override
	public void mouseDragged(MouseEvent e) {
		setPosition(e.getX(), e.getY());
	}

	@Override
	public void mouseEntered(MouseEvent e) {
		setPosition(e.getX(), e.getY());
	}

	@Override
	public void mouseExited(MouseEvent e) {
		setPosition(e.getX(), e.getY());
	}

	@Override
	public void mouseMoved(MouseEvent e) {
		setPosition(e.getX(), e.getY());
	}

	@Override
	public void mousePressed(MouseEvent e) {
		pressButton(e.getButton(), e.getX(), e.getY());
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		releaseButton(e.getButton(), e.getX(), e.getY());
	}

	@Override
	public void release() {
		parentComponent.removeMouseListener(this);
		parentComponent.removeMouseMotionListener(this);
		parentComponent.removeFocusListener(this);
		clearButtons();
		clearPresses();
	}

	@Override
	public void focusLost(FocusEvent e) {
		clearButtons();
	}

	@Override
	public void focusGained(FocusEvent e) {
	}
}

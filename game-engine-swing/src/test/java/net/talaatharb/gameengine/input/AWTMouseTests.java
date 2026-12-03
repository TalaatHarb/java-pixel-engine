package net.talaatharb.gameengine.input;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Canvas;
import java.awt.event.FocusEvent;
import java.awt.event.MouseEvent;

import org.junit.jupiter.api.Test;

class AWTMouseTests {
	private MouseEvent event(Canvas canvas, int id, int x, int y, int button) {
		return new MouseEvent(canvas, id, 0, 0, x, y, 1, false, button);
	}

	@Test
	void keepsScaledPressPositionsAndTracksDragAndMultipleButtons() {
		Canvas canvas = new Canvas();
		AWTMouse mouse = new AWTMouse(canvas, 2);
		mouse.mousePressed(event(canvas, MouseEvent.MOUSE_PRESSED, 20, 30, Mouse.LEFT));
		mouse.mousePressed(event(canvas, MouseEvent.MOUSE_PRESSED, 24, 34, Mouse.RIGHT));
		mouse.mouseDragged(event(canvas, MouseEvent.MOUSE_DRAGGED, 40, 50, MouseEvent.NOBUTTON));
		assertEquals(20, mouse.getX());
		assertEquals(25, mouse.getY());
		assertTrue(mouse.isButtonPressed(Mouse.LEFT));
		assertTrue(mouse.isButtonPressed(Mouse.RIGHT));
		mouse.mouseReleased(event(canvas, MouseEvent.MOUSE_RELEASED, 40, 50, Mouse.LEFT));
		assertFalse(mouse.isButtonPressed(Mouse.LEFT));
		assertTrue(mouse.isButtonPressed(Mouse.RIGHT));
		assertEquals(new Mouse.Press(Mouse.LEFT, 10, 15), mouse.pollPress());
		assertEquals(new Mouse.Press(Mouse.RIGHT, 12, 17), mouse.pollPress());
		assertNull(mouse.pollPress());
		mouse.focusLost(new FocusEvent(canvas, FocusEvent.FOCUS_LOST));
		assertFalse(mouse.isButtonPressed(Mouse.RIGHT));
		assertEquals(-1, mouse.getButton());
		mouse.release();
		assertEquals(0, canvas.getMouseListeners().length);
		assertEquals(0, canvas.getMouseMotionListeners().length);
		assertEquals(0, canvas.getFocusListeners().length);
	}

	@Test
	void quickClicksAreQueuedAndReleaseClearsPendingEvents() {
		Canvas canvas = new Canvas();
		AWTMouse mouse = new AWTMouse(canvas, 2);
		mouse.mousePressed(event(canvas, MouseEvent.MOUSE_PRESSED, -1, 3, Mouse.LEFT));
		mouse.mouseReleased(event(canvas, MouseEvent.MOUSE_RELEASED, 0, 0, Mouse.LEFT));
		assertEquals(new Mouse.Press(Mouse.LEFT, -1, 1), mouse.pollPress());
		mouse.mousePressed(event(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, Mouse.LEFT));
		mouse.release();
		assertNull(mouse.pollPress());
		assertFalse(mouse.isButtonPressed(Mouse.LEFT));
		assertThrows(IllegalArgumentException.class, () -> new AWTMouse(canvas, 0));
	}

	@Test
	void overflowingPressQueueRetainsMostRecentEvents() {
		Canvas canvas = new Canvas();
		AWTMouse mouse = new AWTMouse(canvas, 1);
		for (int x = 0; x < 1025; x++) {
			mouse.mousePressed(event(canvas, MouseEvent.MOUSE_PRESSED, x, 0, Mouse.LEFT));
			mouse.mouseReleased(event(canvas, MouseEvent.MOUSE_RELEASED, x, 0, Mouse.LEFT));
		}
		for (int x = 1; x < 1025; x++) {
			assertEquals(new Mouse.Press(Mouse.LEFT, x, 0), mouse.pollPress());
		}
		assertNull(mouse.pollPress());
		mouse.release();
	}
}

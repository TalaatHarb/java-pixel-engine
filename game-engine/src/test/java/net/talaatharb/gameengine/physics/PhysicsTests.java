package net.talaatharb.gameengine.physics;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import net.talaatharb.gameengine.physics.Motion.Rect;

class PhysicsTests {
	@Test
	void overlapTestsHandleEdgesAndCorners() {
		assertFalse(Collision.rectangles(0, 0, 10, 10, 10, 0, 5, 5));
		assertTrue(Collision.rectangles(0, 0, 10, 10, 9, 9, 5, 5));
		assertFalse(Collision.circleRectangle(0, 0, 5, 4, 4, 5, 5));
		assertTrue(Collision.circleRectangle(0, 0, 5, 3, 3, 5, 5));
		assertFalse(Collision.circles(0, 0, 5, 10, 0, 5));
		assertTrue(Collision.circles(0, 0, 5, 9, 0, 5));
	}

	@Test
	void movementClipsBothDirectionsWithoutTunneling() {
		List<Rect> walls = List.of(new Rect(20, 0, 5, 10), new Rect(-10, 0, 5, 10),
				new Rect(0, 20, 10, 5), new Rect(0, -10, 10, 5));
		Rect body = new Rect(0, 0, 10, 10);
		assertEquals(10.0, Motion.moveX(body, 100, walls));
		assertEquals(-5.0, Motion.moveX(body, -100, walls));
		assertEquals(10.0, Motion.moveY(body, 100, walls));
		assertEquals(-5.0, Motion.moveY(body, -100, walls));
		assertEquals(3.0, Motion.moveX(body, 3, walls));
		assertThrows(IllegalArgumentException.class, () -> new Rect(0, 0, 0, 1));
	}
}

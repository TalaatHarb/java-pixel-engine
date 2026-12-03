package net.talaatharb.gameengine.physics;

/** Basic collision tests in screen coordinates. Touching edges do not overlap. */
public final class Collision {
	private Collision() {
	}

	public static boolean rectangles(double ax, double ay, double aw, double ah,
			double bx, double by, double bw, double bh) {
		return aw > 0 && ah > 0 && bw > 0 && bh > 0
				&& ax < bx + bw && ax + aw > bx
				&& ay < by + bh && ay + ah > by;
	}

	public static boolean circleRectangle(double x, double y, double radius,
			double rx, double ry, double rw, double rh) {
		if (radius <= 0 || rw <= 0 || rh <= 0) return false;
		double nearestX = Math.max(rx, Math.min(x, rx + rw));
		double nearestY = Math.max(ry, Math.min(y, ry + rh));
		double dx = x - nearestX;
		double dy = y - nearestY;
		return dx * dx + dy * dy < radius * radius;
	}

	public static boolean circles(double ax, double ay, double ar,
			double bx, double by, double br) {
		if (ar <= 0 || br <= 0) return false;
		double dx = ax - bx;
		double dy = ay - by;
		double radius = ar + br;
		return dx * dx + dy * dy < radius * radius;
	}
}

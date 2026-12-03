package net.talaatharb.gameengine.physics;

/** Axis-aligned swept movement against stationary rectangles. */
public final class Motion {
	public record Rect(double x, double y, double width, double height) {
		public Rect {
			if (width <= 0 || height <= 0) {
				throw new IllegalArgumentException("Rectangle dimensions must be positive");
			}
		}
	}

	private Motion() {
	}

	public static double moveX(Rect body, double distance, Iterable<Rect> obstacles) {
		double result = distance;
		for (Rect obstacle : obstacles) {
			if (body.y() >= obstacle.y() + obstacle.height()
					|| body.y() + body.height() <= obstacle.y()) continue;
			if (distance > 0 && body.x() + body.width() <= obstacle.x()) {
				result = Math.min(result, obstacle.x() - body.x() - body.width());
			} else if (distance < 0 && body.x() >= obstacle.x() + obstacle.width()) {
				result = Math.max(result, obstacle.x() + obstacle.width() - body.x());
			}
		}
		return result;
	}

	public static double moveY(Rect body, double distance, Iterable<Rect> obstacles) {
		double result = distance;
		for (Rect obstacle : obstacles) {
			if (body.x() >= obstacle.x() + obstacle.width()
					|| body.x() + body.width() <= obstacle.x()) continue;
			if (distance > 0 && body.y() + body.height() <= obstacle.y()) {
				result = Math.min(result, obstacle.y() - body.y() - body.height());
			} else if (distance < 0 && body.y() >= obstacle.y() + obstacle.height()) {
				result = Math.max(result, obstacle.y() + obstacle.height() - body.y());
			}
		}
		return result;
	}
}

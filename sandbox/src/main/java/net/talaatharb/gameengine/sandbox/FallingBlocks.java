package net.talaatharb.gameengine.sandbox;

import java.util.Random;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;

/** A compact falling-block puzzle; controls are documented in the README. */
public class FallingBlocks extends SwingGame {
	private static final int COLS = 10, ROWS = 20, CELL = 14, LEFT = 20, TOP = 12;
	private static final int[][] SHAPES = {
			{0, 1, 1, 1, 2, 1, 3, 1}, {1, 0, 2, 0, 1, 1, 2, 1},
			{1, 0, 0, 1, 1, 1, 2, 1}, {0, 0, 0, 1, 1, 1, 2, 1},
			{2, 0, 0, 1, 1, 1, 2, 1}, {1, 0, 2, 0, 0, 1, 1, 1},
			{0, 0, 1, 0, 1, 1, 2, 1}
	};
	private static final int[] COLORS = {0x36d6e7, 0xf3d54e, 0xb371e8, 0x5179df,
			0xf19939, 0x62d46f, 0xea6262};
	private final int[][] board = new int[ROWS][COLS];
	private final Random random = new Random();
	private int[] piece;
	private int x, y, color, lines, kind;
	private double elapsed;
	private boolean gameOver;

	public FallingBlocks() {
		super(304, 200, 2, "Falling Blocks");
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		for (int[] row : board) java.util.Arrays.fill(row, 0);
		lines = 0;
		elapsed = 0;
		gameOver = false;
		spawn();
	}

	private void spawn() {
		kind = random.nextInt(SHAPES.length);
		piece = SHAPES[kind].clone();
		color = COLORS[kind];
		x = 3;
		y = 0;
		if (!fits(piece, x, y)) gameOver = true;
	}

	private boolean fits(int[] shape, int px, int py) {
		for (int i = 0; i < shape.length; i += 2) {
			int bx = px + shape[i], by = py + shape[i + 1];
			if (bx < 0 || bx >= COLS || by < 0 || by >= ROWS || board[by][bx] != 0) return false;
		}
		return true;
	}

	private void move(int dx, int dy) {
		if (fits(piece, x + dx, y + dy)) {
			x += dx;
			y += dy;
		} else if (dy > 0) {
			lock();
		}
	}

	private void lock() {
		for (int i = 0; i < piece.length; i += 2) board[y + piece[i + 1]][x + piece[i]] = color;
		for (int row = ROWS - 1; row >= 0; row--) {
			boolean full = true;
			for (int cell : board[row]) if (cell == 0) full = false;
			if (full) {
				for (int r = row; r > 0; r--) System.arraycopy(board[r - 1], 0, board[r], 0, COLS);
				java.util.Arrays.fill(board[0], 0);
				lines++;
				row++;
			}
		}
		spawn();
	}

	@Override
	public void update(long delta) {
		Keyboard keyboard = input.getKeyboard();
		if (keyboard.consumeKeyPress(Keyboard.VK_ESCAPE)) { stop(); return; }
		if (keyboard.consumeKeyPress(Keyboard.VK_R)) { reset(); return; }
		if (gameOver) return;
		if (keyboard.consumeKeyPress(Keyboard.VK_LEFT)) move(-1, 0);
		if (keyboard.consumeKeyPress(Keyboard.VK_RIGHT)) move(1, 0);
		if (keyboard.consumeKeyPress(Keyboard.VK_UP) && kind != 1) {
			int[] rotated = piece.clone();
			for (int i = 0; i < rotated.length; i += 2) {
				rotated[i] = (kind == 0 ? 3 : 2) - piece[i + 1];
				rotated[i + 1] = piece[i];
			}
			if (fits(rotated, x, y)) piece = rotated;
		}
		if (keyboard.consumeKeyPress(Keyboard.VK_SPACE)) {
			while (fits(piece, x, y + 1)) y++;
			lock();
			elapsed = 0;
			return;
		}
		elapsed += delta / 1_000_000_000.0;
		double interval = keyboard.isKeyPressed(Keyboard.VK_DOWN) ? 0.05 : 0.5;
		if (elapsed >= interval) {
			elapsed -= interval;
			move(0, 1);
		}
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(LEFT - 2, TOP - 2, COLS * CELL + 4, ROWS * CELL + 4,
				gameOver ? 0xe94c4c : 0x747c8a);
		renderer.fillRec(LEFT, TOP, COLS * CELL, ROWS * CELL, 0x151b27);
		for (int row = 0; row < ROWS; row++) {
			for (int col = 0; col < COLS; col++) {
				if (board[row][col] != 0) drawCell(renderer, col, row, board[row][col]);
			}
		}
		if (!gameOver) for (int i = 0; i < piece.length; i += 2)
			drawCell(renderer, x + piece[i], y + piece[i + 1], color);
		for (int i = 0; i < Math.min(lines, 20); i++)
			renderer.fillRec(168, TOP + i * 7, 12, 5, 0xf3d54e);
	}

	private void drawCell(Renderer renderer, int col, int row, int cellColor) {
		renderer.fillRec(LEFT + col * CELL + 1, TOP + row * CELL + 1, CELL - 2, CELL - 2, cellColor);
	}
}

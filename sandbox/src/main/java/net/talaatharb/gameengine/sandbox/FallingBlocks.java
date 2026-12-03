package net.talaatharb.gameengine.sandbox;

import java.util.Arrays;
import java.util.Random;

import net.talaatharb.gameengine.SwingGame;
import net.talaatharb.gameengine.graphics.Renderer;
import net.talaatharb.gameengine.input.Keyboard;

/** A compact falling-block puzzle; controls are documented in the README. */
public class FallingBlocks extends SwingGame {
	private static final int COLS = 10, ROWS = 20, CELL = 14, LEFT = 20, TOP = 12;
	private static final int PANEL_X = LEFT + COLS * CELL + 12, PANEL_W = 76;
	private static final int PREVIEW_Y = TOP + 12, PREVIEW_H = 44, PREVIEW_CELL = 12;
	private static final int[][] SHAPES = {
			{0, 1, 1, 1, 2, 1, 3, 1}, {1, 0, 2, 0, 1, 1, 2, 1},
			{1, 0, 0, 1, 1, 1, 2, 1}, {0, 0, 0, 1, 1, 1, 2, 1},
			{2, 0, 0, 1, 1, 1, 2, 1}, {1, 0, 2, 0, 0, 1, 1, 1},
			{0, 0, 1, 0, 1, 1, 2, 1}
	};
	private static final int[] COLORS = {0x36d6e7, 0xf3d54e, 0xb371e8, 0x5179df,
			0xf19939, 0x62d46f, 0xea6262};
	private static final int[] LINE_SCORES = {0, 100, 300, 500, 800};
	private static final int BOARD_BG = 0x151b27, PANEL_BG = 0x1f2737, LABEL = 0x91a9bf, VALUE = 0xf6e9bd;
	private final int[][] board = new int[ROWS][COLS];
	private final Random random;
	private int[] piece;
	private int x, y, color, kind, nextKind, lines, score;
	private double elapsed;
	private boolean gameOver;

	public FallingBlocks() {
		this(new Random());
	}

	FallingBlocks(Random random) {
		super(304, PANEL_X + PANEL_W + 12, 2, "Falling Blocks");
		this.random = random;
	}

	@Override
	public void setup() {
		super.setup();
		reset();
	}

	void reset() {
		for (int[] row : board) Arrays.fill(row, 0);
		lines = 0;
		score = 0;
		elapsed = 0;
		gameOver = false;
		nextKind = random.nextInt(SHAPES.length);
		spawn();
	}

	private int level() {
		return lines / 10 + 1;
	}

	private void spawn() {
		kind = nextKind;
		nextKind = random.nextInt(SHAPES.length);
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
		int cleared = 0;
		for (int row = ROWS - 1; row >= 0; row--) {
			boolean full = true;
			for (int cell : board[row]) if (cell == 0) full = false;
			if (full) {
				for (int r = row; r > 0; r--) System.arraycopy(board[r - 1], 0, board[r], 0, COLS);
				Arrays.fill(board[0], 0);
				cleared++;
				row++;
			}
		}
		score += LINE_SCORES[cleared] * level();
		lines += cleared;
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
			int dropped = 0;
			while (fits(piece, x, y + 1)) { y++; dropped++; }
			score += dropped * 2;
			lock();
			elapsed = 0;
			return;
		}
		elapsed += delta / 1_000_000_000.0;
		boolean soft = keyboard.isKeyPressed(Keyboard.VK_DOWN);
		double interval = soft ? 0.05 : Math.max(0.08, 0.5 - (level() - 1) * 0.045);
		if (elapsed >= interval) {
			elapsed -= interval;
			if (soft && fits(piece, x, y + 1)) score++;
			move(0, 1);
		}
	}

	@Override
	public void render(Renderer renderer) {
		renderer.fillRec(LEFT - 2, TOP - 2, COLS * CELL + 4, ROWS * CELL + 4,
				gameOver ? 0xe94c4c : 0x747c8a);
		renderer.fillRec(LEFT, TOP, COLS * CELL, ROWS * CELL, BOARD_BG);
		for (int row = 0; row < ROWS; row++) {
			for (int col = 0; col < COLS; col++) {
				if (board[row][col] != 0) drawCell(renderer, col, row, board[row][col]);
			}
		}
		if (!gameOver) for (int i = 0; i < piece.length; i += 2)
			drawCell(renderer, x + piece[i], y + piece[i + 1], color);

		int centerX = PANEL_X + PANEL_W / 2;
		renderer.textCentered("NEXT", centerX, TOP, LABEL, 1);
		renderer.fillRec(PANEL_X, PREVIEW_Y, PANEL_W, PREVIEW_H, PANEL_BG);
		drawPreview(renderer, nextKind);
		drawStat(renderer, "SCORE", score, PREVIEW_Y + PREVIEW_H + 14);
		drawStat(renderer, "LEVEL", level(), PREVIEW_Y + PREVIEW_H + 44);
		drawStat(renderer, "LINES", lines, PREVIEW_Y + PREVIEW_H + 74);
		renderer.textCentered("R RESTART", centerX, TOP + ROWS * CELL - 18, LABEL, 1);
		renderer.textCentered("ESC QUIT", centerX, TOP + ROWS * CELL - 8, LABEL, 1);

		if (gameOver) {
			int boardCenter = LEFT + COLS * CELL / 2;
			renderer.fillRec(LEFT, TOP + 110, COLS * CELL, 48, 0x000000);
			renderer.textCentered("GAME OVER", boardCenter, TOP + 118, 0xe94c4c, 2);
			renderer.textCentered("PRESS R", boardCenter, TOP + 140, VALUE, 1);
		}
	}

	private void drawStat(Renderer renderer, String label, int value, int top) {
		int centerX = PANEL_X + PANEL_W / 2;
		renderer.textCentered(label, centerX, top, LABEL, 1);
		renderer.textCentered(Integer.toString(value), centerX, top + 10, VALUE, 1);
	}

	// Centers the piece by its occupied cells so every shape sits in the middle of the box.
	private void drawPreview(Renderer renderer, int previewKind) {
		int[] shape = SHAPES[previewKind];
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
		int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
		for (int i = 0; i < shape.length; i += 2) {
			minX = Math.min(minX, shape[i]);
			maxX = Math.max(maxX, shape[i]);
			minY = Math.min(minY, shape[i + 1]);
			maxY = Math.max(maxY, shape[i + 1]);
		}
		int pieceW = (maxX - minX + 1) * PREVIEW_CELL;
		int pieceH = (maxY - minY + 1) * PREVIEW_CELL;
		int originX = PANEL_X + (PANEL_W - pieceW) / 2;
		int originY = PREVIEW_Y + (PREVIEW_H - pieceH) / 2;
		for (int i = 0; i < shape.length; i += 2) {
			renderer.fillRec(originX + (shape[i] - minX) * PREVIEW_CELL + 1,
					originY + (shape[i + 1] - minY) * PREVIEW_CELL + 1,
					PREVIEW_CELL - 2, PREVIEW_CELL - 2, COLORS[previewKind]);
		}
	}

	private void drawCell(Renderer renderer, int col, int row, int cellColor) {
		renderer.fillRec(LEFT + col * CELL + 1, TOP + row * CELL + 1, CELL - 2, CELL - 2, cellColor);
	}
}

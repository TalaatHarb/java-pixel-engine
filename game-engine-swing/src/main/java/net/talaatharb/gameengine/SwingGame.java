package net.talaatharb.gameengine;

import java.awt.Canvas;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferStrategy;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import lombok.extern.slf4j.Slf4j;
import net.talaatharb.gameengine.graphics.AWTSpriteSheetLoader;
import net.talaatharb.gameengine.graphics.SwingRenderer;
import net.talaatharb.gameengine.input.AWTInput;

@Slf4j
public abstract class SwingGame extends Game {

	private BufferStrategy bufferStrategy;

	private Canvas canvas;

	private JFrame frame;

	public SwingGame() {
		this(DEFAULT_HEIGHT, DEFAULT_WIDTH, DEFAULT_SCALE, DEFAULT_TITLE);
	}

	public SwingGame(final int height, final int width, final int scale,
			final String title) {
		super(height, width, scale, title);
		log.debug(String.format("Game: %s constructed using Swing", title));
	}

	public SwingGame(final int height, final int width, final String title) {
		this(height, width, DEFAULT_SCALE, title);
	}

	@Override
	protected void renderGame() {
		if (bufferStrategy == null) {
			this.canvas.createBufferStrategy(3);
			bufferStrategy = this.canvas.getBufferStrategy();
		}
		final Graphics graphics = bufferStrategy.getDrawGraphics();

		// Clear with black color
		renderer.clear();

		render(renderer);

		// Draw layer
		graphics.drawImage(((SwingRenderer) renderer).getImage(), 0, 0,
				canvas.getWidth(), canvas.getHeight(), null);

		graphics.dispose();
		bufferStrategy.show();
	}

	public void setup() {
		this.renderer = new SwingRenderer(this.width, this.height);

		this.frame = new JFrame(this.title);
		this.frame.setResizable(false);

		this.canvas = new Canvas();
		this.canvas.setPreferredSize(new Dimension(this.scale * this.width,
				this.scale * this.height));

		this.frame.add(this.canvas);
		this.frame.pack();
		this.frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
		this.frame.setLocationRelativeTo(null);
		this.frame.setVisible(true);
		this.frame.setAlwaysOnTop(true);
		input = new AWTInput(canvas, this.scale);
		spriteSheetLoader = new AWTSpriteSheetLoader();
		final Game game = this;
		frame.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				game.stop();
			}
		});

		this.canvas.requestFocus();
	}

	@Override
	protected void onStop() {
		if (frame != null) {
			SwingUtilities.invokeLater(frame::dispose);
		}
	}
}

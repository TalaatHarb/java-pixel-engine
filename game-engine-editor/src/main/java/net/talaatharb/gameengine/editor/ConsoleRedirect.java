package net.talaatharb.gameengine.editor;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.util.function.Consumer;

/** Copies System.out and System.err lines (e.g. script println) to the editor console. */
final class ConsoleRedirect {
	private static volatile Consumer<String> sink;
	private static boolean installed;

	private ConsoleRedirect() {
	}

	static synchronized void install() {
		if (!installed) {
			installed = true;
			System.setOut(tee(System.out));
			System.setErr(tee(System.err));
		}
	}

	static void setSink(Consumer<String> consumer) {
		sink = consumer;
	}

	private static PrintStream tee(PrintStream original) {
		Charset charset = Charset.forName(System.getProperty(
				original == System.err ? "stderr.encoding" : "stdout.encoding",
				Charset.defaultCharset().name()));
		OutputStream lines = new OutputStream() {
			private final ByteArrayOutputStream line = new ByteArrayOutputStream();

			@Override
			public synchronized void write(int b) {
				original.write(b);
				if (b == '\n') {
					flushLine();
				} else if (b != '\r') {
					line.write(b);
				}
			}

			@Override
			public synchronized void write(byte[] bytes, int offset, int length) {
				for (int i = offset; i < offset + length; i++) {
					write(bytes[i]);
				}
			}

			@Override
			public void flush() {
				original.flush();
			}

			private void flushLine() {
				Consumer<String> target = sink;
				if (target != null) {
					target.accept(new String(line.toByteArray(), charset));
				}
				line.reset();
			}
		};
		return new PrintStream(lines, true, charset);
	}
}

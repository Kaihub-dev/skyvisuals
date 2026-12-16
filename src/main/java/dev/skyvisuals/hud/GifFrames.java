package dev.skyvisuals.hud;

import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Decodes an animated GIF into full frames (each one composited like a browser does, honoring frame offsets and
 * disposal) with their delays. Frames are scaled down to at most {@code maxHeight} pixels tall.
 */
public final class GifFrames {
	private GifFrames() {}

	public record Decoded(List<BufferedImage> frames, List<Integer> delaysMs) {}

	public static Decoded read(Path file, int maxFrames, int maxHeight) throws IOException {
		try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
			if (in == null) throw new IOException("cannot open " + file.getFileName());
			Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
			if (!readers.hasNext()) throw new IOException("no GIF reader");
			ImageReader reader = readers.next();
			try {
				reader.setInput(in, false);
				int count = Math.min(maxFrames, reader.getNumImages(true));
				int width = 0;
				int height = 0;
				IIOMetadata stream = reader.getStreamMetadata();
				if (stream != null) {
					Node screen = child(stream.getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
					if (screen != null) {
						width = intAttr(screen, "logicalScreenWidth", 0);
						height = intAttr(screen, "logicalScreenHeight", 0);
					}
				}
				List<BufferedImage> frames = new ArrayList<>();
				List<Integer> delays = new ArrayList<>();
				BufferedImage canvas = null;
				for (int i = 0; i < count; i++) {
					BufferedImage frame = reader.read(i);
					Node meta = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
					Node desc = child(meta, "ImageDescriptor");
					Node control = child(meta, "GraphicControlExtension");
					int fx = desc == null ? 0 : intAttr(desc, "imageLeftPosition", 0);
					int fy = desc == null ? 0 : intAttr(desc, "imageTopPosition", 0);
					int delay = control == null ? 10 : intAttr(control, "delayTime", 10);
					String disposal = control == null ? "none" : attr(control, "disposalMethod", "none");
					if (canvas == null) {
						int cw = Math.max(width, fx + frame.getWidth());
						int ch = Math.max(height, fy + frame.getHeight());
						canvas = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
					}
					BufferedImage before = disposal.equals("restoreToPrevious") ? copy(canvas) : null;
					Graphics2D g = canvas.createGraphics();
					g.drawImage(frame, fx, fy, null);
					g.dispose();
					frames.add(scale(copy(canvas), maxHeight));
					delays.add(Math.max(20, (delay <= 1 ? 10 : delay) * 10));
					if (disposal.equals("restoreToBackgroundColor")) {
						Graphics2D clear = canvas.createGraphics();
						clear.setComposite(java.awt.AlphaComposite.Clear);
						clear.fillRect(fx, fy, frame.getWidth(), frame.getHeight());
						clear.dispose();
					} else if (before != null) {
						canvas = before;
					}
				}
				if (frames.isEmpty()) throw new IOException("GIF has no frames");
				return new Decoded(frames, delays);
			} finally {
				reader.dispose();
			}
		}
	}

	static BufferedImage scale(BufferedImage img, int maxHeight) {
		if (img.getHeight() <= maxHeight) return img;
		float k = maxHeight / (float) img.getHeight();
		int w = Math.max(1, Math.round(img.getWidth() * k));
		BufferedImage out = new BufferedImage(w, maxHeight, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(img, 0, 0, w, maxHeight, null);
		g.dispose();
		return out;
	}

	private static BufferedImage copy(BufferedImage src) {
		BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.drawImage(src, 0, 0, null);
		g.dispose();
		return out;
	}

	private static Node child(Node node, String name) {
		for (Node n = node.getFirstChild(); n != null; n = n.getNextSibling()) if (n.getNodeName().equals(name)) return n;
		return null;
	}

	private static String attr(Node node, String name, String fallback) {
		Node a = node.getAttributes() == null ? null : node.getAttributes().getNamedItem(name);
		return a == null ? fallback : a.getNodeValue();
	}

	private static int intAttr(Node node, String name, int fallback) {
		try {
			return Integer.parseInt(attr(node, name, String.valueOf(fallback)));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}

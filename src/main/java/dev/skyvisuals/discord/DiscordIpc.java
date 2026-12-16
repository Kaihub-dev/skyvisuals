package dev.skyvisuals.discord;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Minimal client for the local Discord app's IPC socket (the one Rich Presence uses): a named pipe on Windows, a Unix
 * socket elsewhere. Frames are a little-endian opcode and length followed by JSON. Nothing leaves your computer; the
 * Discord app shows the activity on your profile.
 */
final class DiscordIpc implements Closeable {
	static final int HANDSHAKE = 0, FRAME = 1;
	private final RandomAccessFile pipe;
	private final SocketChannel socket;

	private DiscordIpc(RandomAccessFile pipe, SocketChannel socket) {
		this.pipe = pipe;
		this.socket = socket;
	}

	/** Connects to the first Discord socket found and does the handshake, or throws when Discord is not running. */
	static DiscordIpc connect(String clientId) throws IOException {
		DiscordIpc ipc = open();
		JsonObject hello = new JsonObject();
		hello.addProperty("v", 1);
		hello.addProperty("client_id", clientId);
		ipc.send(HANDSHAKE, hello);
		JsonObject ready = ipc.read();
		if (!"READY".equals(ready.has("evt") && !ready.get("evt").isJsonNull() ? ready.get("evt").getAsString() : null)) {
			ipc.close();
			throw new IOException("Discord refused the connection: " + ready);
		}
		return ipc;
	}

	private static DiscordIpc open() throws IOException {
		boolean windows = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
		for (int i = 0; i < 10; i++) {
			if (windows) {
				try {
					return new DiscordIpc(new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw"), null);
				} catch (IOException ignored) {
					// try the next pipe number
				}
			} else {
				for (String dir : new String[] {System.getenv("XDG_RUNTIME_DIR"), System.getenv("TMPDIR"), "/tmp"}) {
					if (dir == null) continue;
					Path p = Path.of(dir, "discord-ipc-" + i);
					if (!Files.exists(p)) continue;
					SocketChannel ch = SocketChannel.open(StandardProtocolFamily.UNIX);
					ch.connect(UnixDomainSocketAddress.of(p));
					return new DiscordIpc(null, ch);
				}
			}
		}
		throw new IOException("Discord is not running");
	}

	void send(int op, JsonObject payload) throws IOException {
		byte[] json = payload.toString().getBytes(StandardCharsets.UTF_8);
		ByteBuffer frame = ByteBuffer.allocate(8 + json.length).order(ByteOrder.LITTLE_ENDIAN);
		frame.putInt(op).putInt(json.length).put(json).flip();
		if (pipe != null) pipe.write(frame.array());
		else while (frame.hasRemaining()) socket.write(frame);
	}

	JsonObject read() throws IOException {
		ByteBuffer head = readFully(8).order(ByteOrder.LITTLE_ENDIAN);
		head.getInt();
		int length = head.getInt();
		if (length < 0 || length > 1 << 20) throw new IOException("Bad Discord frame length " + length);
		return JsonParser.parseString(new String(readFully(length).array(), StandardCharsets.UTF_8)).getAsJsonObject();
	}

	private ByteBuffer readFully(int n) throws IOException {
		ByteBuffer buf = ByteBuffer.allocate(n);
		if (pipe != null) {
			pipe.readFully(buf.array());
		} else {
			while (buf.hasRemaining()) if (socket.read(buf) < 0) throw new IOException("Discord closed the connection");
			buf.flip();
		}
		return buf;
	}

	@Override
	public void close() {
		try {
			if (pipe != null) pipe.close();
			if (socket != null) socket.close();
		} catch (IOException ignored) {
			// already gone
		}
	}
}

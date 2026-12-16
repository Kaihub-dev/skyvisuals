package dev.skyvisuals.config;

import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;

/** Writes ARGB ints as "#AARRGGBB" so the JSON stays readable; reads either form. */
public final class HexColorAdapter extends TypeAdapter<Integer> {
	@Override
	public void write(JsonWriter out, Integer value) throws IOException {
		out.value(toHex(value == null ? 0 : value));
	}

	@Override
	public Integer read(JsonReader in) throws IOException {
		if (in.peek() == JsonToken.NUMBER) {
			return (int) in.nextLong();
		}
		Integer parsed = parse(in.nextString());
		return parsed == null ? 0xFFFFFFFF : parsed;
	}

	public static String toHex(int argb) {
		return String.format("#%08X", argb);
	}

	/** Accepts "#RRGGBB", "#AARRGGBB" (with or without '#'). Returns null if invalid. */
	public static Integer parse(String s) {
		if (s == null) return null;
		String t = s.trim();
		if (t.startsWith("#")) t = t.substring(1);
		if (t.length() != 6 && t.length() != 8) return null;
		try {
			long v = Long.parseLong(t, 16);
			return t.length() == 6 ? (int) (0xFF000000L | v) : (int) v;
		} catch (NumberFormatException e) {
			return null;
		}
	}
}

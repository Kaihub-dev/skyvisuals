package dev.skyvisuals.ui;

import java.util.function.IntPredicate;

/** Minimal single-line text editing state (cursor, insert, delete). Pure Java (unit-tested). */
public final class TextInput {
	private String text;
	private int cursor;
	private final int maxLength;
	private final IntPredicate allowed;

	public TextInput(String initial, int maxLength, IntPredicate allowed) {
		this.text = initial == null ? "" : initial;
		this.maxLength = maxLength;
		this.allowed = allowed;
		this.cursor = this.text.length();
	}

	public String text() {
		return text;
	}

	public int cursor() {
		return cursor;
	}

	public void set(String s) {
		text = s == null ? "" : s;
		cursor = text.length();
	}

	public void insert(String s) {
		StringBuilder clean = new StringBuilder();
		s.codePoints().filter(allowed).forEach(clean::appendCodePoint);
		String add = clean.toString();
		int room = maxLength - text.length();
		if (room <= 0 || add.isEmpty()) return;
		if (add.length() > room) add = add.substring(0, room);
		text = text.substring(0, cursor) + add + text.substring(cursor);
		cursor += add.length();
	}

	public void backspace() {
		if (cursor > 0) {
			text = text.substring(0, cursor - 1) + text.substring(cursor);
			cursor--;
		}
	}

	public void delete() {
		if (cursor < text.length()) text = text.substring(0, cursor) + text.substring(cursor + 1);
	}

	public void left() {
		cursor = Math.max(0, cursor - 1);
	}

	public void right() {
		cursor = Math.min(text.length(), cursor + 1);
	}

	public void home() {
		cursor = 0;
	}

	public void end() {
		cursor = text.length();
	}
}

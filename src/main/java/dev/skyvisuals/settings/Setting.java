package dev.skyvisuals.settings;

import dev.skyvisuals.config.SkyVisualsConfig;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * One editable option, independent of any UI. The settings screen renders a control per setting type; tests
 * exercise get/set/reset/validation without Minecraft.
 */
public abstract sealed class Setting<T> permits Setting.Bool, Setting.Num, Setting.Choice, Setting.Color, Setting.Text {
	public final String id;
	public final String label;
	public final String description;
	public final Category category;
	public final LiveEffect effect;
	private final Function<SkyVisualsConfig, T> getter;
	private final BiConsumer<SkyVisualsConfig, T> setter;
	private final Supplier<T> defaultValue;
	private final Function<SkyVisualsConfig, T> contextualDefault;
	private Predicate<SkyVisualsConfig> visibleIf = c -> true;

	protected Setting(Builder<T, ?> b) {
		this.id = Objects.requireNonNull(b.id);
		this.label = Objects.requireNonNull(b.label);
		this.description = b.description == null ? "" : b.description;
		this.category = Objects.requireNonNull(b.category);
		this.effect = b.effect;
		this.getter = Objects.requireNonNull(b.getter);
		this.setter = Objects.requireNonNull(b.setter);
		this.contextualDefault = b.contextualDefault;
		this.defaultValue = b.defaultValue != null ? b.defaultValue : () -> b.getter.apply(new SkyVisualsConfig());
		if (b.visibleIf != null) this.visibleIf = b.visibleIf;
	}

	public T get(SkyVisualsConfig cfg) {
		return getter.apply(cfg);
	}

	/** Normalizes (clamps) then stores the value. */
	public void set(SkyVisualsConfig cfg, T value) {
		setter.accept(cfg, normalize(value));
	}

	protected T normalize(T value) {
		return value;
	}

	public T defaultValue() {
		return defaultValue.get();
	}

	private T defaultFor(SkyVisualsConfig cfg) {
		return contextualDefault == null ? defaultValue() : contextualDefault.apply(cfg);
	}

	public void reset(SkyVisualsConfig cfg) {
		set(cfg, defaultFor(cfg));
	}

	public boolean isDefault(SkyVisualsConfig cfg) {
		return Objects.equals(get(cfg), defaultFor(cfg));
	}

	public boolean isVisible(SkyVisualsConfig cfg) {
		return visibleIf.test(cfg);
	}

	/** @return an error message for the current value, or null when valid. */
	public String validate(SkyVisualsConfig cfg) {
		return null;
	}

	public boolean matches(String query) {
		if (query == null || query.isBlank()) return true;
		String q = query.trim().toLowerCase(Locale.ROOT);
		return label.toLowerCase(Locale.ROOT).contains(q)
			|| description.toLowerCase(Locale.ROOT).contains(q)
			|| id.toLowerCase(Locale.ROOT).contains(q);
	}

	// ---- concrete types -------------------------------------------------------------------------------------

	public static final class Bool extends Setting<Boolean> {
		Bool(Builder<Boolean, ?> b) {
			super(b);
		}

		public void toggle(SkyVisualsConfig cfg) {
			set(cfg, !get(cfg));
		}
	}

	/** Numeric slider. Integer settings use {@code decimals = 0} and are stored through a rounding setter. */
	public static final class Num extends Setting<Float> {
		public final float min;
		public final float max;
		public final float step;
		public final int decimals;
		public final String unit;

		Num(NumBuilder b) {
			super(b);
			this.min = b.min;
			this.max = b.max;
			this.step = b.step;
			this.decimals = b.decimals;
			this.unit = b.unit == null ? "" : b.unit;
		}

		@Override
		protected Float normalize(Float value) {
			float v = value == null || value.isNaN() ? min : value;
			if (step > 0) v = Math.round(v / step) * step;
			v = Math.max(min, Math.min(max, v));
			double scale = Math.pow(10, Math.max(0, decimals));
			return (float) (Math.round(v * scale) / scale);
		}

		public float fraction(SkyVisualsConfig cfg) {
			return max == min ? 0 : (get(cfg) - min) / (max - min);
		}

		public void setFraction(SkyVisualsConfig cfg, float f) {
			set(cfg, min + Math.max(0, Math.min(1, f)) * (max - min));
		}

		public void nudge(SkyVisualsConfig cfg, int direction) {
			set(cfg, get(cfg) + direction * (step > 0 ? step : (max - min) / 100f));
		}

		public String format(float v) {
			String s = decimals == 0 ? Integer.toString(Math.round(v)) : String.format(Locale.ROOT, "%." + decimals + "f", v);
			return unit.isEmpty() ? s : s + unit;
		}

		/** Parse typed text; returns null when not a number. */
		public static Float parse(String text) {
			if (text == null) return null;
			try {
				return Float.parseFloat(text.trim().replace(',', '.'));
			} catch (NumberFormatException e) {
				return null;
			}
		}
	}

	/** Pick one of a fixed list of strings (enums are adapted to this). */
	public static final class Choice extends Setting<String> {
		private final Supplier<List<String>> options;
		private final Function<String, String> display;

		Choice(ChoiceBuilder b) {
			super(b);
			this.options = b.options;
			this.display = b.display == null ? s -> s : b.display;
		}

		public List<String> options() {
			return options.get();
		}

		public String display(String value) {
			return display.apply(value);
		}

		@Override
		protected String normalize(String value) {
			List<String> opts = options();
			return opts.contains(value) ? value : (opts.isEmpty() ? value : opts.getFirst());
		}
	}

	public static final class Color extends Setting<Integer> {
		Color(Builder<Integer, ?> b) {
			super(b);
		}
	}

	public static final class Text extends Setting<String> {
		private final Function<String, String> validator;
		public final boolean isPath;
		/** Secret (API key): the UI shows dots instead of the value. */
		public final boolean masked;

		Text(TextBuilder b) {
			super(b);
			this.validator = b.validator;
			this.isPath = b.isPath;
			this.masked = b.masked;
		}

		@Override
		protected String normalize(String value) {
			return value == null ? "" : value;
		}

		@Override
		public String validate(SkyVisualsConfig cfg) {
			return validateValue(get(cfg));
		}

		/** Validate a value that has not been committed yet (text being typed). */
		public String validateValue(String value) {
			return validator == null ? null : validator.apply(value);
		}
	}

	// ---- builders -------------------------------------------------------------------------------------------

	public static class Builder<T, B extends Builder<T, B>> {
		String id;
		String label;
		String description;
		Category category;
		LiveEffect effect = LiveEffect.NONE;
		Function<SkyVisualsConfig, T> getter;
		BiConsumer<SkyVisualsConfig, T> setter;
		Supplier<T> defaultValue;
		Function<SkyVisualsConfig, T> contextualDefault;
		Predicate<SkyVisualsConfig> visibleIf;

		@SuppressWarnings("unchecked")
		B self() {
			return (B) this;
		}

		public B id(String id) { this.id = id; return self(); }
		public B label(String label) { this.label = label; return self(); }
		public B desc(String d) { this.description = d; return self(); }
		public B category(Category c) { this.category = c; return self(); }
		public B effect(LiveEffect e) { this.effect = e; return self(); }
		public B bind(Function<SkyVisualsConfig, T> g, BiConsumer<SkyVisualsConfig, T> s) { this.getter = g; this.setter = s; return self(); }
		public B contextualDefault(Function<SkyVisualsConfig, T> d) { this.contextualDefault = d; return self(); }
		public B defaultValue(Supplier<T> d) { this.defaultValue = d; return self(); }
		public B visibleIf(Predicate<SkyVisualsConfig> p) { this.visibleIf = p; return self(); }
	}

	public static final class BoolBuilder extends Builder<Boolean, BoolBuilder> {
		public Bool build() { return new Bool(this); }
	}

	public static final class ColorBuilder extends Builder<Integer, ColorBuilder> {
		public Color build() { return new Color(this); }
	}

	public static final class NumBuilder extends Builder<Float, NumBuilder> {
		float min;
		float max;
		float step;
		int decimals = 2;
		String unit;

		public NumBuilder range(float min, float max, float step) { this.min = min; this.max = max; this.step = step; return this; }
		public NumBuilder decimals(int d) { this.decimals = d; return this; }
		public NumBuilder unit(String u) { this.unit = u; return this; }
		public Num build() { return new Num(this); }
	}

	public static final class ChoiceBuilder extends Builder<String, ChoiceBuilder> {
		Supplier<List<String>> options;
		Function<String, String> display;

		public ChoiceBuilder options(Supplier<List<String>> o) { this.options = o; return this; }
		public ChoiceBuilder display(Function<String, String> d) { this.display = d; return this; }
		public Choice build() { return new Choice(this); }
	}

	public static final class TextBuilder extends Builder<String, TextBuilder> {
		Function<String, String> validator;
		boolean isPath;
		boolean masked;

		public TextBuilder validator(Function<String, String> v) { this.validator = v; return this; }
		public TextBuilder path() { this.isPath = true; return this; }
		public TextBuilder masked() { this.masked = true; return this; }
		public Text build() { return new Text(this); }
	}
}

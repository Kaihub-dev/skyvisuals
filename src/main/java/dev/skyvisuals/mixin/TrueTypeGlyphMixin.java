package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import dev.skyvisuals.render.FontQuality;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Thin text shadow for the bundled fonts. Vanilla offsets the shadow (and bold) by one GUI pixel, which is 2-4 screen
 * pixels and looks muddy under a thin TTF font. For Sky Visuals fonts only, the shadow is one screen pixel and bold
 * is two screen pixels (never more than one GUI pixel).
 * <p>
 * Target class: {@code com.mojang.blaze3d.font.TrueTypeGlyphProvider$Glyph} (26.2), constructor, call
 * {@code GlyphInfo.simple(float)}.
 */
@Mixin(targets = "com.mojang.blaze3d.font.TrueTypeGlyphProvider$Glyph")
abstract class TrueTypeGlyphMixin {
	@Shadow
	@Final
	TrueTypeGlyphProvider this$0;

	@ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/font/GlyphInfo;simple(F)Lcom/mojang/blaze3d/font/GlyphInfo;"))
	private GlyphInfo skyvisuals$thinShadow(GlyphInfo original) {
		if (!FontQuality.OURS.contains(this$0)) return original;
		float px = 1.0F / Math.max(1.0F, FontQuality.lastOversample());
		float advance = original.getAdvance();
		float shadow = px;
		float bold = Math.min(1.0F, 2 * px);
		return new GlyphInfo() {
			@Override
			public float getAdvance() {
				return advance;
			}

			@Override
			public float getShadowOffset() {
				return shadow;
			}

			@Override
			public float getBoldOffset() {
				return bold;
			}
		};
	}
}

package dev.skyvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import dev.skyvisuals.render.FontQuality;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.FontPresets;
import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Lets the "custom" font preset read a TTF from {@code config/skyvisuals/} through Minecraft's normal TTF provider.
 * Only the placeholder file {@code skyvisuals:font/custom.ttf} is redirected; every other font loads as usual.
 * A missing or invalid user file falls back to the bundled sans font, and the chat/HUD then use the vanilla font
 * (see {@link FontPresets#resolve}).
 * <p>
 * Target class: {@link TrueTypeGlyphProviderDefinition}
 * (net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition, 26.2).
 */
@Mixin(TrueTypeGlyphProviderDefinition.class)
abstract class TrueTypeGlyphProviderDefinitionMixin {
	private static final Identifier CUSTOM = SkyVisualsClient.id("font/custom.ttf");
	private static final Identifier FALLBACK = SkyVisualsClient.id("font/inter.ttf");

	private static final String PROVIDER_INIT =
		"Lcom/mojang/blaze3d/font/TrueTypeGlyphProvider;<init>(Ljava/nio/ByteBuffer;Lorg/lwjgl/util/freetype/FT_Face;FFFFLjava/lang/String;)V";

	private boolean skyvisuals$ours() {
		return SkyVisualsClient.MOD_ID.equals(((TrueTypeGlyphProviderDefinition) (Object) this).location().getNamespace());
	}

	/**
	 * Target: private {@code load(ResourceManager)}, {@code new TrueTypeGlyphProvider(...)} argument 3 (oversample).
	 * Sky Visuals fonts are rasterized at the GUI scale so each glyph texel is one screen pixel.
	 */
	@ModifyArg(method = "load", at = @At(value = "INVOKE", target = PROVIDER_INIT), index = 3)
	private float skyvisuals$oversample(float original) {
		return skyvisuals$ours() ? FontQuality.oversample() : original;
	}

	/** Same call, argument 5 (vertical shift): snapped to whole screen pixels for Sky Visuals fonts. */
	@ModifyArg(method = "load", at = @At(value = "INVOKE", target = PROVIDER_INIT), index = 5)
	private float skyvisuals$shiftY(float original) {
		return skyvisuals$ours() ? FontQuality.snap(original, FontQuality.oversample()) : original;
	}

	/** Same call, the created provider: remembered so its glyphs get the thin shadow ({@link TrueTypeGlyphMixin}). */
	@ModifyExpressionValue(method = "load", at = @At(value = "NEW", target = "com/mojang/blaze3d/font/TrueTypeGlyphProvider"))
	private TrueTypeGlyphProvider skyvisuals$remember(TrueTypeGlyphProvider provider) {
		if (skyvisuals$ours()) FontQuality.OURS.add(provider);
		return provider;
	}

	/** Target: private {@code load(ResourceManager)}, call {@code ResourceManager.open(Identifier)}. */
	@WrapOperation(method = "load", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/packs/resources/ResourceManager;open(Lnet/minecraft/resources/Identifier;)Ljava/io/InputStream;"))
	private InputStream skyvisuals$customFont(ResourceManager manager, Identifier location, Operation<InputStream> original) throws java.io.IOException {
		if (!CUSTOM.equals(location)) return original.call(manager, location);
		Path dir = SkyVisualsClient.configManager().assetDir();
		String path = SkyVisualsClient.cfg().chat.customFontPath;
		FontPresets.CustomFontStatus status = FontPresets.checkCustomFont(dir, path);
		if (status == FontPresets.CustomFontStatus.OK) {
			Path file = FontPresets.customFontFile(dir, path);
			SkyVisualsClient.LOGGER.info("Loading custom font {}", file);
			return Files.newInputStream(file);
		}
		boolean customInUse = FontPresets.CUSTOM.equals(SkyVisualsClient.cfg().chat.fontFamily)
			|| FontPresets.CUSTOM.equals(SkyVisualsClient.cfg().hud.hudFontFamily);
		if (customInUse && status != FontPresets.CustomFontStatus.EMPTY_PATH) {
			SkyVisualsClient.LOGGER.warn(FontPresets.describe(status, dir, path));
		}
		return original.call(manager, FALLBACK);
	}
}

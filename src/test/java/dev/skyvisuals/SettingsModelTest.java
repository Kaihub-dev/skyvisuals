package dev.skyvisuals;

import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.settings.Category;
import dev.skyvisuals.settings.Setting;
import dev.skyvisuals.settings.SettingsRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SettingsModelTest {
	@TempDir
	Path dir;

	@Test
	void everySpecOptionIsEditable() {
		SettingsRegistry r = new SettingsRegistry(dir);
		String[] required = {
			"itemAnimation.itemScale", "itemAnimation.itemOffsetX", "itemAnimation.itemOffsetY", "itemAnimation.itemOffsetZ",
			"itemAnimation.swingSpeedMultiplier", "itemAnimation.ignoreHaste", "itemAnimation.equipSpeedMultiplier",
			"itemAnimation.bobbing", "itemAnimation.sway",
			"chat.backgroundEnabled", "chat.backgroundColor", "chat.backgroundOpacity", "chat.cornerRadius", "chat.messageSpacing",
			"chat.fontFamily", "chat.customFontPath", "chat.textShadow", "chat.fadeOutSeconds", "chat.chatWidth", "chat.chatHeight",
			"chat.timestamps",
			"hud.hotbarStyle", "hud.hotbarScale", "hud.hotbarOpacity", "hud.hotbarOffsetX", "hud.hotbarOffsetY",
			"hud.hotbarBackgroundColor", "hud.selectedSlotColor", "hud.selectedSlotScale", "hud.showSlotNumbers",
			"hud.healthStyle", "hud.hungerStyle", "hud.hudFontFamily",
			"skybox.enabled", "skybox.mode", "skybox.staticImagePath", "skybox.frameFolderPath", "skybox.frameRate",
			"skybox.scrollSpeedX", "skybox.scrollSpeedY", "skybox.rotationSpeed", "skybox.dayImagePath", "skybox.nightImagePath",
			"skybox.brightness", "skybox.tint", "skybox.target",
			"motionBlur.enabled", "motionBlur.strength", "motionBlur.samples"
		};
		for (String id : required) assertNotNull(r.byId(id), id);
		Set<String> ids = new HashSet<>();
		for (Setting<?> s : r.all()) assertTrue(ids.add(s.id), "duplicate id " + s.id);
	}

	@Test
	void defaultsAreVanillaAndReportedAsDefault() {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		for (Setting<?> s : r.all()) assertTrue(s.isDefault(cfg), s.id);
	}

	@Test
	void numbersAreClampedAndSnapped() {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		Setting.Num scale = (Setting.Num) r.byId("itemAnimation.itemScale");
		scale.set(cfg, 10F);
		assertEquals(3.0F, cfg.itemAnimation.itemScale);
		scale.set(cfg, 1.23F);
		assertEquals(1.25F, cfg.itemAnimation.itemScale, 1e-6);
		Setting.Num samples = (Setting.Num) r.byId("motionBlur.samples");
		samples.set(cfg, 7.6F);
		assertEquals(8, cfg.motionBlur.samples);
		samples.nudge(cfg, -1);
		assertEquals(7, cfg.motionBlur.samples);
		assertNull(Setting.Num.parse("abc"));
		assertEquals(1.5F, Setting.Num.parse(" 1,5 "));
	}

	@Test
	void choiceRejectsUnknownValues() {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		Setting.Choice style = (Setting.Choice) r.byId("hud.hotbarStyle");
		style.set(cfg, "ROUNDED");
		assertEquals(SkyVisualsConfig.HotbarStyle.ROUNDED, cfg.hud.hotbarStyle);
		style.set(cfg, "NOT_A_STYLE");
		assertEquals(SkyVisualsConfig.HotbarStyle.VANILLA, cfg.hud.hotbarStyle);
	}

	@Test
	void resetCategoryOnlyTouchesThatCategory() {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		cfg.itemAnimation.itemScale = 2F;
		cfg.chat.timestamps = true;
		r.resetCategory(cfg, Category.ITEM_ANIMATION);
		assertEquals(1F, cfg.itemAnimation.itemScale);
		assertTrue(cfg.chat.timestamps);
		r.resetAll(cfg);
		assertFalse(cfg.chat.timestamps);
		assertTrue(ConfigManager.sameContent(cfg, new SkyVisualsConfig()));
	}

	@Test
	void resetSkyboxClearsOverrides() {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		r.setSkyTarget("minecraft:the_end");
		((Setting.Bool) r.byId("skybox.override")).set(cfg, true);
		assertTrue(cfg.skybox.dimensionOverrides.containsKey("minecraft:the_end"));
		r.resetCategory(cfg, Category.SKYBOX);
		assertTrue(cfg.skybox.dimensionOverrides.isEmpty());
		assertEquals("", r.skyTarget());
	}

	@Test
	void skyTargetEditsOverrideNotGlobal() {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		Setting.Num brightness = (Setting.Num) r.byId("skybox.brightness");
		r.setSkyTarget("minecraft:the_end");
		((Setting.Bool) r.byId("skybox.override")).set(cfg, true);
		brightness.set(cfg, 0.5F);
		assertEquals(0.5F, cfg.skybox.dimensionOverrides.get("minecraft:the_end").brightness);
		assertEquals(1.0F, cfg.skybox.brightness);
		((Setting.Bool) r.byId("skybox.override")).set(cfg, false);
		assertFalse(cfg.skybox.dimensionOverrides.containsKey("minecraft:the_end"));
	}

	@Test
	void pathValidationReportsMissingFiles() throws Exception {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		cfg.skybox.staticImagePath = "skyboxes/none.png";
		assertNotNull(r.byId("skybox.staticImagePath").validate(cfg));
		Files.createDirectories(dir.resolve("skyboxes"));
		Files.write(dir.resolve("skyboxes/none.png"), new byte[] {1});
		assertNull(r.byId("skybox.staticImagePath").validate(cfg));
		assertNotNull(r.validateFrameFolder("skyboxes/missing"));
		assertEquals("Folder has no .png frames", r.validateFrameFolder("."));
		assertNotNull(r.validateImageFile("skyboxes/none.jpg"));
	}

	@Test
	void patternValidation() {
		assertNull(SettingsRegistry.validatePattern("^Party > .*"));
		assertNotNull(SettingsRegistry.validatePattern("(unclosed"));
	}

	@Test
	void searchFindsAcrossCategories() {
		SettingsRegistry r = new SettingsRegistry(dir);
		assertTrue(r.search("opacity").stream().anyMatch(s -> s.category == Category.CHAT));
		assertTrue(r.search("opacity").stream().anyMatch(s -> s.category == Category.HUD));
		assertTrue(r.search("haste").stream().allMatch(s -> s.category == Category.ITEM_ANIMATION));
		assertEquals(r.all().size(), r.search("").size());
	}

	@Test
	void visibilityDependsOnOtherSettings() {
		SettingsRegistry r = new SettingsRegistry(dir);
		SkyVisualsConfig cfg = new SkyVisualsConfig();
		assertFalse(r.byId("chat.customFontPath").isVisible(cfg));
		cfg.chat.fontFamily = "custom";
		assertTrue(r.byId("chat.customFontPath").isVisible(cfg));
		assertFalse(r.byId("skybox.frameRate").isVisible(cfg));
		cfg.skybox.mode = SkyVisualsConfig.SkyboxMode.FRAME_SEQUENCE;
		assertTrue(r.byId("skybox.frameRate").isVisible(cfg));
	}
}

package dev.skyvisuals;

import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.config.SkyVisualsConfig.SkyboxSettings;
import dev.skyvisuals.sky.SkyboxSelector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SkyboxSelectionTest {
	@Test
	void disabledMeansVanilla() {
		SkyVisualsConfig.Skybox sky = new SkyVisualsConfig().skybox;
		assertNull(SkyboxSelector.select(sky, "minecraft:overworld"));
	}

	@Test
	void globalAppliesWithoutOverride() {
		SkyVisualsConfig.Skybox sky = new SkyVisualsConfig().skybox;
		sky.enabled = true;
		assertSame(sky, SkyboxSelector.select(sky, "minecraft:overworld"));
	}

	@Test
	void overrideReplacesGlobalForItsDimensionOnly() {
		SkyVisualsConfig.Skybox sky = new SkyVisualsConfig().skybox;
		sky.enabled = true;
		SkyboxSettings end = new SkyboxSettings();
		end.mode = SkyVisualsConfig.SkyboxMode.PRESET;
		sky.dimensionOverrides.put("minecraft:the_end", end);
		assertSame(end, SkyboxSelector.select(sky, "minecraft:the_end"));
		assertSame(sky, SkyboxSelector.select(sky, "minecraft:overworld"));
	}

	@Test
	void disabledOverrideKeepsVanillaInThatDimension() {
		SkyVisualsConfig.Skybox sky = new SkyVisualsConfig().skybox;
		sky.enabled = true;
		SkyboxSettings off = new SkyboxSettings();
		off.enabled = false;
		sky.dimensionOverrides.put("minecraft:the_end", off);
		assertNull(SkyboxSelector.select(sky, "minecraft:the_end"));
	}

	@Test
	void masterSwitchWinsOverOverrides() {
		SkyVisualsConfig.Skybox sky = new SkyVisualsConfig().skybox;
		sky.dimensionOverrides.put("minecraft:the_end", new SkyboxSettings());
		assertNull(SkyboxSelector.select(sky, "minecraft:the_end"));
	}

	@Test
	void dayFactorFollowsSun() {
		assertEquals(1.0F, SkyboxSelector.dayFactor(0.0F), 1e-6);
		assertEquals(0.0F, SkyboxSelector.dayFactor((float) Math.PI), 1e-6);
		assertEquals(0.5F, SkyboxSelector.dayFactor((float) (Math.PI / 2)), 1e-5);
	}

	@Test
	void frameIndexLoops() {
		assertEquals(0, SkyboxSelector.frameIndex(0, 10, 5));
		assertEquals(3, SkyboxSelector.frameIndex(0.35, 10, 5));
		assertEquals(0, SkyboxSelector.frameIndex(0.5, 10, 5));
		assertEquals(0, SkyboxSelector.frameIndex(1, 10, 0));
	}

	@Test
	void uvOffsetsWrap() {
		SkyboxSettings s = new SkyboxSettings();
		s.rotationSpeed = 36;
		assertEquals(0.5F, SkyboxSelector.uOffset(s, 5), 1e-5);
		assertEquals(0.0F, SkyboxSelector.uOffset(s, 10), 1e-5);
		s.scrollSpeedY = 0.25F;
		assertEquals(0.25F, SkyboxSelector.vOffset(s, 5), 1e-5);
	}
}

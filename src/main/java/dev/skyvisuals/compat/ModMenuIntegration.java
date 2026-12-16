package dev.skyvisuals.compat;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.skyvisuals.ui.SettingsScreen;

/** Optional: adds a "Configure" button in Mod Menu that opens the Sky Visuals screen. Loaded only if Mod Menu is present. */
public final class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return SettingsScreen::new;
	}
}

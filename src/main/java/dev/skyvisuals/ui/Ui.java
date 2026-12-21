package dev.skyvisuals.ui;

import dev.skyvisuals.config.SkyVisualsConfig;
import dev.skyvisuals.settings.Setting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

/** What controls and popups need from the settings screen. */
interface Ui {
	SkyVisualsConfig cfg();

	Font font();

	/** Called after a control wrote a new value. */
	void changed(Setting<?> setting);

	void openPopup(Popup popup);

	void closePopup();

	/** Seconds since the screen opened, for animations. */
	float time();

	interface Popup {
		void render(GuiGraphicsExtractor g, int mouseX, int mouseY);

		/** @return true if the click was inside the popup (and handled). */
		boolean mouseClicked(double mx, double my, int button);

		default boolean mouseDragged(double mx, double my) {
			return false;
		}

		default void scroll(double amount) {
		}

		default void mouseReleased() {
		}

		default boolean keyPressed(KeyEvent e) {
			return false;
		}

		default boolean charTyped(CharacterEvent e) {
			return false;
		}

		/** Modal popups block everything behind them; others close on an outside click. */
		default boolean modal() {
			return false;
		}

		default void onClose() {
		}
	}
}

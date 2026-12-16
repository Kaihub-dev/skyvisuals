package dev.skyvisuals.account;

import com.google.gson.reflect.TypeToken;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import dev.skyvisuals.SkyVisualsClient;
import dev.skyvisuals.config.ConfigManager;
import dev.skyvisuals.mixin.MinecraftAccountAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Saved Microsoft accounts and switching between them on the title screen. Only each account's name, id and
 * Microsoft refresh token are saved, in {@code config/skyvisuals/accounts.json} (never in the settings file or a share
 * code). The account the launcher started with is kept in memory so you can switch back. Switching replaces the
 * game's user, profile, user API, chat-signing keys and report context, the same pieces the game sets up at start.
 */
public final class Accounts {
	/** A saved account. */
	public static final class Saved {
		public String name = "";
		public String uuid = "";
		public String refreshToken = "";

		UUID id() {
			return UUID.fromString(uuid);
		}
	}

	/** What the switcher is doing, for the panel. */
	public enum Phase { IDLE, WORKING, WAITING_FOR_CODE, DONE, FAILED }

	private static final List<Saved> saved = new ArrayList<>();
	private static final Map<UUID, Supplier<PlayerSkin>> skins = new HashMap<>();
	private static @Nullable User launcherUser;
	private static boolean loaded;

	private static volatile Phase phase = Phase.IDLE;
	private static volatile String message = "";
	private static volatile MicrosoftLogin.@Nullable DeviceCode code;
	/** Bumped to cancel a running sign-in. */
	private static volatile int attempt;

	private Accounts() {}

	private static Path file() {
		return SkyVisualsClient.configManager().assetDir().resolve("accounts.json");
	}

	private static void load() {
		if (loaded) return;
		loaded = true;
		launcherUser = Minecraft.getInstance().getUser();
		Path f = file();
		if (!Files.exists(f)) return;
		try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
			List<Saved> list = ConfigManager.GSON.fromJson(r, new TypeToken<List<Saved>>() {}.getType());
			if (list != null) for (Saved s : list) {
				if (s == null || s.name == null || s.refreshToken == null || s.refreshToken.isBlank()) continue;
				try {
					s.id();
					saved.add(s);
				} catch (RuntimeException ignored) {
					// a damaged entry is dropped
				}
			}
		} catch (IOException | RuntimeException e) {
			SkyVisualsClient.LOGGER.warn("Could not read saved accounts: {}", e.getMessage());
		}
	}

	private static synchronized void save() {
		Path f = file();
		try {
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling("accounts.json.tmp");
			try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				ConfigManager.GSON.toJson(saved, w);
			}
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			SkyVisualsClient.LOGGER.warn("Could not save accounts: {}", e.getMessage());
		}
	}

	// ---- what the panel shows --------------------------------------------------------------------------------------

	/** One row of the switcher. {@code saved} is null for the launcher account when it is not also saved. */
	public record Entry(String name, UUID uuid, @Nullable Saved saved, boolean current) {}

	public static List<Entry> entries() {
		load();
		Minecraft mc = Minecraft.getInstance();
		UUID now = mc.getUser().getProfileId();
		List<Entry> out = new ArrayList<>();
		boolean launcherSaved = false;
		for (Saved s : saved) {
			if (launcherUser != null && s.id().equals(launcherUser.getProfileId())) launcherSaved = true;
		}
		if (launcherUser != null && !launcherSaved) out.add(new Entry(launcherUser.getName(), launcherUser.getProfileId(), null, launcherUser.getProfileId().equals(now)));
		for (Saved s : saved) out.add(new Entry(s.name, s.id(), s, s.id().equals(now)));
		return out;
	}

	public static Phase phase() {
		return phase;
	}

	public static String message() {
		return message;
	}

	public static MicrosoftLogin.@Nullable DeviceCode code() {
		return code;
	}

	/** The account's skin (the default skin until it has loaded). */
	public static PlayerSkin skin(UUID uuid, String name) {
		Supplier<PlayerSkin> s = skins.get(uuid);
		if (s == null) {
			PlayerSkin fallback = DefaultPlayerSkin.get(uuid);
			CompletableFuture<Supplier<PlayerSkin>> lookup = CompletableFuture.supplyAsync(() -> {
				Minecraft mc = Minecraft.getInstance();
				ProfileResult r = mc.services().sessionService().fetchProfile(uuid, false);
				GameProfile p = r != null ? r.profile() : new GameProfile(uuid, name);
				return mc.getSkinManager().createLookup(p, false);
			}, Util.nonCriticalIoPool());
			s = () -> lookup.isDone() && !lookup.isCompletedExceptionally() ? lookup.join().get() : fallback;
			skins.put(uuid, s);
		}
		return s.get();
	}

	// ---- actions ----------------------------------------------------------------------------------------------------

	/** Stops a sign-in that is waiting for the code, and clears the message. */
	public static void cancel() {
		attempt++;
		code = null;
		phase = Phase.IDLE;
		message = "";
	}

	/** Starts adding an account: gets a code, then waits until the player has entered it on microsoft.com/link. */
	public static void add() {
		load();
		int mine = ++attempt;
		phase = Phase.WORKING;
		message = "Asking Microsoft for a code…";
		code = null;
		Util.ioPool().execute(() -> {
			try {
				MicrosoftLogin.DeviceCode c = MicrosoftLogin.startDeviceCode();
				if (mine != attempt) return;
				code = c;
				phase = Phase.WAITING_FOR_CODE;
				message = "Waiting for you to sign in…";
				Optional<MicrosoftLogin.MsTokens> tokens = Optional.empty();
				while (tokens.isEmpty()) {
					if (System.currentTimeMillis() > c.expiresAt()) throw new MicrosoftLogin.LoginException("The sign-in code expired, try again");
					Thread.sleep(c.interval() * 1000L);
					if (mine != attempt) return;
					tokens = MicrosoftLogin.pollDeviceCode(c);
				}
				code = null;
				phase = Phase.WORKING;
				message = "Signing in to Minecraft…";
				MicrosoftLogin.Session session = MicrosoftLogin.minecraft(tokens.get().accessToken());
				if (mine != attempt) return;
				remember(session, tokens.get().refreshToken());
				apply(session, mine, "Added and switched to " + session.name());
			} catch (MicrosoftLogin.LoginException e) {
				fail(mine, e.getMessage());
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (RuntimeException e) {
				SkyVisualsClient.LOGGER.warn("Account sign-in failed", e);
				fail(mine, "Sign-in failed, try again");
			}
		});
	}

	/** Switches to a row of the panel. */
	public static void switchTo(Entry entry) {
		load();
		if (entry.current() || phase == Phase.WORKING) return;
		int mine = ++attempt;
		code = null;
		if (entry.saved() == null) {
			if (launcherUser != null) {
				phase = Phase.WORKING;
				Minecraft.getInstance().execute(() -> applyUser(launcherUser, mine, "Switched to " + launcherUser.getName()));
			}
			return;
		}
		Saved s = entry.saved();
		phase = Phase.WORKING;
		message = "Switching to " + s.name + "…";
		Util.ioPool().execute(() -> {
			try {
				MicrosoftLogin.MsTokens tokens = MicrosoftLogin.refresh(s.refreshToken);
				MicrosoftLogin.Session session = MicrosoftLogin.minecraft(tokens.accessToken());
				if (mine != attempt) return;
				remember(session, tokens.refreshToken().isEmpty() ? s.refreshToken : tokens.refreshToken());
				apply(session, mine, "Switched to " + session.name());
			} catch (MicrosoftLogin.LoginException e) {
				fail(mine, e.getMessage());
			} catch (RuntimeException e) {
				SkyVisualsClient.LOGGER.warn("Account switch failed", e);
				fail(mine, "Switching failed, try again");
			}
		});
	}

	public static void remove(Entry entry) {
		if (entry.saved() == null || entry.current()) return;
		synchronized (Accounts.class) {
			saved.remove(entry.saved());
		}
		save();
	}

	/** Saves (or updates) an account with its newest refresh token; Microsoft hands out a new one on each use. */
	private static synchronized void remember(MicrosoftLogin.Session session, String refreshToken) {
		Saved s = null;
		for (Saved x : saved) if (x.uuid.equals(session.uuid().toString())) s = x;
		if (s == null) {
			s = new Saved();
			saved.add(s);
		}
		s.name = session.name();
		s.uuid = session.uuid().toString();
		s.refreshToken = refreshToken;
		save();
	}

	private static void fail(int mine, String why) {
		if (mine != attempt) return;
		code = null;
		phase = Phase.FAILED;
		message = why;
	}

	private static void apply(MicrosoftLogin.Session session, int mine, String done) {
		User user = new User(session.name(), session.uuid(), session.accessToken(), session.xuid(), Optional.empty());
		Minecraft.getInstance().execute(() -> applyUser(user, mine, done));
	}

	/** Render thread: makes {@code user} the game's account. */
	private static void applyUser(User user, int mine, String done) {
		if (mine != attempt) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			fail(mine, "Leave the world before switching accounts");
			return;
		}
		MinecraftAccountAccessor a = (MinecraftAccountAccessor) mc;
		UserApiService api;
		try {
			api = new YggdrasilAuthenticationService(mc.getProxy()).createUserApiService(user.getAccessToken());
		} catch (RuntimeException e) {
			SkyVisualsClient.LOGGER.warn("Could not create the user API for the new account", e);
			api = UserApiService.OFFLINE;
		}
		UserApiService userApi = api;
		a.skyvisuals$setUser(user);
		a.skyvisuals$setProfileFuture(CompletableFuture.supplyAsync(() -> mc.services().sessionService().fetchProfile(user.getProfileId(), true), Util.nonCriticalIoPool()));
		a.skyvisuals$setUserApiService(userApi);
		a.skyvisuals$setUserPropertiesFuture(CompletableFuture.supplyAsync(() -> {
			try {
				return userApi.fetchProperties();
			} catch (Exception e) {
				return UserApiService.OFFLINE_PROPERTIES;
			}
		}, Util.nonCriticalIoPool()));
		a.skyvisuals$setProfileKeyPairManager(ProfileKeyPairManager.create(userApi, user, mc.gameDirectory.toPath()));
		a.skyvisuals$setReportingContext(ReportingContext.create(ReportEnvironment.local(), userApi));
		dev.skyvisuals.ui.Figure.forgetYourSkin();
		SkyVisualsClient.LOGGER.info("Sky Visuals switched account to {}", user.getName());
		phase = Phase.DONE;
		message = done;
	}
}

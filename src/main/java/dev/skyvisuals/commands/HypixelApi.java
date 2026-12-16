package dev.skyvisuals.commands;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Hypixel API lookups for {@code !stats}. Only ever started by the user pressing Send on a stats card. The API key is
 * the user's own and is sent only to api.hypixel.net in the {@code API-Key} header; the username goes to Mojang's
 * profile API to get the UUID.
 */
public final class HypixelApi {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private static volatile Map<String, double[]> skillTables;

	public record Lookup(SkyblockStats.Result stats, List<String> armor, List<String> equipment) {}

	private HypixelApi() {}

	public static CompletableFuture<Lookup> lookup(String username, String apiKey) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				JsonObject profile = get("https://api.mojang.com/users/profiles/minecraft/" + URLEncoder.encode(username, StandardCharsets.UTF_8), null);
				if (profile == null || !profile.has("id")) throw new IllegalStateException("No Minecraft account named " + username);
				String uuid = profile.get("id").getAsString();
				String name = profile.has("name") ? profile.get("name").getAsString() : username;
				if (skillTables == null || skillTables.isEmpty()) {
					JsonObject res = get("https://api.hypixel.net/v2/resources/skyblock/skills", null);
					skillTables = res == null ? java.util.Map.of() : SkyblockStats.parseSkillTables(res);
				}
				JsonObject profiles = get("https://api.hypixel.net/v2/skyblock/profiles?uuid=" + uuid, apiKey);
				if (profiles == null || !profiles.has("success") || !profiles.get("success").getAsBoolean()) {
					String cause = profiles != null && profiles.has("cause") ? profiles.get("cause").getAsString() : "request failed";
					throw new IllegalStateException("Hypixel API: " + cause);
				}
				SkyblockStats.Result r = SkyblockStats.parse(name, uuid, profiles, skillTables);
				return new Lookup(r, itemNames(r.armorData()), itemNames(r.equipmentData()));
			} catch (RuntimeException e) {
				throw e;
			} catch (Exception e) {
				throw new IllegalStateException(e.getMessage(), e);
			}
		});
	}

	private static JsonObject get(String url, String apiKey) throws Exception {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).header("User-Agent", "SkyVisuals-Mod");
		if (apiKey != null) b.header("API-Key", apiKey);
		HttpResponse<String> res = HTTP.send(b.GET().build(), HttpResponse.BodyHandlers.ofString());
		String body = res.body();
		if (res.statusCode() == 404 || res.statusCode() == 204 || body == null || body.isBlank()) return null;
		JsonObject json;
		try {
			json = JsonParser.parseString(body).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IllegalStateException("HTTP " + res.statusCode() + " from " + URI.create(url).getHost());
		}
		if (res.statusCode() == 429 && !json.has("cause")) throw new IllegalStateException("rate limited by " + URI.create(url).getHost());
		return json;
	}

	/** Item display names from a base64, gzipped NBT inventory blob ({@code {i:[{tag:{display:{Name:...}}}]}}). */
	static List<String> itemNames(String base64) {
		List<String> names = new ArrayList<>();
		if (base64 == null || base64.isEmpty()) return names;
		try {
			byte[] bytes = Base64.getDecoder().decode(base64);
			CompoundTag root = NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtAccounter.unlimitedHeap());
			ListTag items = root.getListOrEmpty("i");
			for (int i = 0; i < items.size(); i++) {
				CompoundTag item = items.getCompoundOrEmpty(i);
				String n = item.getCompoundOrEmpty("tag").getCompoundOrEmpty("display").getStringOr("Name", "");
				names.add(SkyblockStats.stripFormatting(n));
			}
		} catch (Exception e) {
			names.add("(could not read items)");
		}
		return SkyblockStats.nonEmpty(names);
	}
}

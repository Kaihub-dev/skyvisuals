package dev.skyvisuals.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Microsoft sign-in for Minecraft: Java Edition with a device code (the player types a short code on
 * microsoft.com/link in their own browser; this mod never sees a password). Steps: Microsoft account token
 * (login.live.com, the public Minecraft launcher client) → Xbox Live user token → XSTS token for Minecraft →
 * Minecraft access token → profile. Blocking calls; run them off the render thread. Tokens are never logged.
 */
public final class MicrosoftLogin {
	private static final String CLIENT_ID = "00000000402b5328";
	private static final String SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

	private MicrosoftLogin() {}

	public record DeviceCode(String userCode, String deviceCode, String verificationUri, int interval, long expiresAt) {}

	public record MsTokens(String accessToken, String refreshToken) {}

	/** A signed-in Minecraft session. */
	public record Session(String name, UUID uuid, String accessToken, Optional<String> xuid) {}

	/** A sign-in step failed; the message is safe to show to the player. */
	public static final class LoginException extends Exception {
		public LoginException(String message) {
			super(message);
		}
	}

	public static DeviceCode startDeviceCode() throws LoginException {
		JsonObject o = postForm("https://login.live.com/oauth20_connect.srf",
			Map.of("client_id", CLIENT_ID, "scope", SCOPE, "response_type", "device_code"));
		if (!o.has("user_code")) throw new LoginException("Microsoft did not give a sign-in code");
		return new DeviceCode(o.get("user_code").getAsString(), o.get("device_code").getAsString(),
			o.get("verification_uri").getAsString(), Math.max(1, o.get("interval").getAsInt()),
			System.currentTimeMillis() + o.get("expires_in").getAsLong() * 1000);
	}

	/** One poll for the device code: empty while the player has not finished signing in. */
	public static Optional<MsTokens> pollDeviceCode(DeviceCode code) throws LoginException {
		JsonObject o = postForm("https://login.live.com/oauth20_token.srf", Map.of("client_id", CLIENT_ID,
			"device_code", code.deviceCode(), "grant_type", "urn:ietf:params:oauth:grant-type:device_code"));
		if (o.has("access_token")) return Optional.of(tokens(o));
		String error = o.has("error") ? o.get("error").getAsString() : "";
		if (error.equals("authorization_pending") || error.equals("slow_down")) return Optional.empty();
		if (error.equals("expired_token")) throw new LoginException("The sign-in code expired, try again");
		if (error.equals("authorization_declined")) throw new LoginException("Sign-in was cancelled");
		throw new LoginException("Microsoft sign-in failed" + (error.isEmpty() ? "" : " (" + error + ")"));
	}

	public static MsTokens refresh(String refreshToken) throws LoginException {
		JsonObject o = postForm("https://login.live.com/oauth20_token.srf", Map.of("client_id", CLIENT_ID,
			"scope", SCOPE, "grant_type", "refresh_token", "refresh_token", refreshToken));
		if (!o.has("access_token")) throw new LoginException("This account's sign-in expired, remove it and add it again");
		return tokens(o);
	}

	private static MsTokens tokens(JsonObject o) {
		return new MsTokens(o.get("access_token").getAsString(), o.has("refresh_token") ? o.get("refresh_token").getAsString() : "");
	}

	/** Microsoft account token → Minecraft session. */
	public static Session minecraft(String msAccessToken) throws LoginException {
		JsonObject xblBody = new JsonObject();
		JsonObject xblProps = new JsonObject();
		xblProps.addProperty("AuthMethod", "RPS");
		xblProps.addProperty("SiteName", "user.auth.xboxlive.com");
		xblProps.addProperty("RpsTicket", msAccessToken);
		xblBody.add("Properties", xblProps);
		xblBody.addProperty("RelyingParty", "http://auth.xboxlive.com");
		xblBody.addProperty("TokenType", "JWT");
		Response xbl = postJson("https://user.auth.xboxlive.com/user/authenticate", xblBody, null);
		if (xbl.status != 200) throw new LoginException("Xbox Live sign-in failed (" + xbl.status + ")");
		String xblToken = xbl.json.get("Token").getAsString();

		JsonObject xstsBody = new JsonObject();
		JsonObject xstsProps = new JsonObject();
		xstsProps.addProperty("SandboxId", "RETAIL");
		JsonArray userTokens = new JsonArray();
		userTokens.add(xblToken);
		xstsProps.add("UserTokens", userTokens);
		xstsBody.add("Properties", xstsProps);
		xstsBody.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
		xstsBody.addProperty("TokenType", "JWT");
		Response xsts = postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsBody, null);
		if (xsts.status == 401) throw new LoginException(xstsError(xsts.json.has("XErr") ? xsts.json.get("XErr").getAsLong() : 0));
		if (xsts.status != 200) throw new LoginException("Xbox Live sign-in failed (" + xsts.status + ")");
		JsonObject claims = xsts.json.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject();
		String uhs = claims.get("uhs").getAsString();
		Optional<String> xuid = claims.has("xid") ? Optional.of(claims.get("xid").getAsString()) : Optional.empty();

		JsonObject mcBody = new JsonObject();
		mcBody.addProperty("identityToken", "XBL3.0 x=" + uhs + ";" + xsts.json.get("Token").getAsString());
		Response mc = postJson("https://api.minecraftservices.com/authentication/login_with_xbox", mcBody, null);
		if (mc.status == 429) throw new LoginException("Too many sign-ins, wait a minute and try again");
		if (mc.status != 200) throw new LoginException("Minecraft sign-in failed (" + mc.status + ")");
		String mcToken = mc.json.get("access_token").getAsString();

		Response profile = get("https://api.minecraftservices.com/minecraft/profile", mcToken);
		if (profile.status == 404) throw new LoginException("This Microsoft account does not own Minecraft: Java Edition");
		if (profile.status != 200) throw new LoginException("Could not load the Minecraft profile (" + profile.status + ")");
		return new Session(profile.json.get("name").getAsString(), parseUuid(profile.json.get("id").getAsString()), mcToken, xuid);
	}

	static String xstsError(long code) {
		if (code == 2148916233L) return "This Microsoft account has no Xbox profile yet, sign in on minecraft.net once";
		if (code == 2148916235L) return "Xbox Live is not available in this account's country";
		if (code == 2148916236L || code == 2148916237L) return "This account needs adult verification on xbox.com";
		if (code == 2148916238L) return "This is a child account, an adult must add it to a Microsoft family";
		return "Xbox Live refused the sign-in" + (code == 0 ? "" : " (" + code + ")");
	}

	/** A Mojang id with or without dashes. */
	static UUID parseUuid(String id) {
		if (id.contains("-")) return UUID.fromString(id);
		return UUID.fromString(id.replaceFirst("(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{12})", "$1-$2-$3-$4-$5"));
	}

	// ---- HTTP -------------------------------------------------------------------------------------------------------

	private record Response(int status, JsonObject json) {}

	private static JsonObject postForm(String url, Map<String, String> form) throws LoginException {
		String body = form.entrySet().stream()
			.map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
			.collect(Collectors.joining("&"));
		return send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/x-www-form-urlencoded")
			.POST(HttpRequest.BodyPublishers.ofString(body))).json;
	}

	private static Response postJson(String url, JsonObject body, String bearer) throws LoginException {
		HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/json")
			.header("Accept", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString()));
		if (bearer != null) b.header("Authorization", "Bearer " + bearer);
		return send(b);
	}

	private static Response get(String url, String bearer) throws LoginException {
		return send(HttpRequest.newBuilder(URI.create(url)).header("Authorization", "Bearer " + bearer).GET());
	}

	private static Response send(HttpRequest.Builder b) throws LoginException {
		try {
			HttpResponse<String> r = HTTP.send(b.timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString());
			String text = r.body() == null ? "" : r.body().strip();
			JsonObject json = text.startsWith("{") ? JsonParser.parseString(text).getAsJsonObject() : new JsonObject();
			return new Response(r.statusCode(), json);
		} catch (IOException | RuntimeException e) {
			throw new LoginException("Could not reach the sign-in servers, check your internet");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new LoginException("Sign-in was cancelled");
		}
	}
}

package dev.skyvisuals.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A posable player-shaped model drawn in a GUI box (your skin, or any 64x64 humanoid texture such as the zombie),
 * optionally wearing armor. Each figure owns its models, because the pose is read when the frame is drawn, after all
 * figures were submitted. The armor is drawn right after the body in the same picture (see GuiSkinRendererMixin).
 */
public final class Figure {
	/** Armor slots in the order they are put on. */
	public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/**
	 * Armor worn by a figure, like a SkyBlock set: a player-head helmet (its texture hash on textures.minecraft.net, or
	 * null), dyed leather chestplate, leggings and boots (ARGB colors), and a size per slot in {@link #SLOTS} order
	 * (0 = not worn, 1 = normal; values in between and above make a piece pop on).
	 */
	public record Armor(String headHash, int chest, int legs, int boots, float[] size) {}

	/** Cosmetics worn by a figure (cape, wings, halo, accessories), drawn like in the world; time in ticks for motion. */
	public record Outfit(String cape, String wings, float wingSize, float wingSpeed, boolean wingsGlow, boolean halo,
			String hat, String back, String shoulder, float time) {
		public static Outfit of(dev.skyvisuals.config.SkyVisualsConfig.Cosmetics c, float time) {
			return new Outfit(c.cape, c.wings, c.wingSize, c.wingSpeed, c.wingsGlow, c.halo, c.hat, c.back, c.shoulder, time);
		}
	}

	private record Worn(PlayerModel body, Armor armor, Outfit outfit, boolean slim) {}

	private static final Map<Model.Simple, Worn> WORN = new IdentityHashMap<>();
	private static ArmorModelSet<HumanoidModel<?>> wideArmor;
	private static ArmorModelSet<HumanoidModel<?>> slimArmor;
	private static Supplier<PlayerSkin> yourSkin;
	private static final Map<String, java.util.concurrent.CompletableFuture<java.util.Optional<PlayerSkin>>> HEADS = new java.util.HashMap<>();
	private static ModelPart skull;
	private final PlayerModel wide;
	private final PlayerModel slim;
	/** The same parts as {@link #wide} and {@link #slim}, as the plain model the GUI skin picture takes. */
	private final Model.Simple wideSimple;
	private final Model.Simple slimSimple;

	Figure() {
		var models = Minecraft.getInstance().getEntityModels();
		wide = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
		slim = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		wideSimple = new Model.Simple(wide.root(), RenderTypes::entityTranslucent);
		slimSimple = new Model.Simple(slim.root(), RenderTypes::entityTranslucent);
	}

	/** After an account switch: the next {@link #yourSkin()} looks the new account up without waiting for it. */
	public static void forgetYourSkin() {
		yourSkin = () -> {
			var user = Minecraft.getInstance().getUser();
			return dev.skyvisuals.account.Accounts.skin(user.getProfileId(), user.getName());
		};
	}

	/** The skin of the account you are logged in with (a default skin until it has downloaded). */
	static PlayerSkin yourSkin() {
		if (yourSkin == null) {
			Minecraft mc = Minecraft.getInstance();
			yourSkin = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
		}
		return yourSkin.get();
	}

	void draw(GuiGraphicsExtractor g, PlayerSkin skin, Consumer<PlayerModel> pose, float pitch, float yaw, int x0, int y0, int x1, int y1) {
		draw(g, skin.body().texturePath(), skin.model() == PlayerModelType.SLIM, pose, null, pitch, yaw, x0, y0, x1, y1);
	}

	void draw(GuiGraphicsExtractor g, Identifier texture, boolean slimArms, Consumer<PlayerModel> pose, float pitch, float yaw,
			int x0, int y0, int x1, int y1) {
		draw(g, texture, slimArms, pose, null, pitch, yaw, x0, y0, x1, y1);
	}

	void draw(GuiGraphicsExtractor g, Identifier texture, boolean slimArms, Consumer<PlayerModel> pose, Armor armor, float pitch, float yaw,
			int x0, int y0, int x1, int y1) {
		draw(g, texture, slimArms, pose, armor, null, pitch, yaw, x0, y0, x1, y1);
	}

	/** Your skin wearing an outfit. */
	void draw(GuiGraphicsExtractor g, PlayerSkin skin, Consumer<PlayerModel> pose, Outfit outfit, float pitch, float yaw, int x0, int y0, int x1, int y1) {
		draw(g, skin.body().texturePath(), skin.model() == PlayerModelType.SLIM, pose, null, outfit, pitch, yaw, x0, y0, x1, y1);
	}

	/** Draws the figure filling the box height; {@code pose} sets part rotations on a freshly reset model. */
	void draw(GuiGraphicsExtractor g, Identifier texture, boolean slimArms, Consumer<PlayerModel> pose, Armor armor, Outfit outfit,
			float pitch, float yaw, int x0, int y0, int x1, int y1) {
		PlayerModel m = slimArms ? slim : wide;
		Model.Simple simple = slimArms ? slimSimple : wideSimple;
		m.head.resetPose();
		m.hat.resetPose();
		m.body.resetPose();
		m.rightArm.resetPose();
		m.leftArm.resetPose();
		m.rightLeg.resetPose();
		m.leftLeg.resetPose();
		if (pose != null) pose.accept(m);
		// a worn head covers the head underneath, as in game; until it has popped on, the head shows
		boolean helmet = armor != null && armor.headHash() != null && armor.size()[0] >= 0.9F && headTexture(armor.headHash()) != null;
		m.head.visible = !helmet;
		m.hat.visible = !helmet;
		if (armor == null && outfit == null) WORN.remove(simple);
		else WORN.put(simple, new Worn(m, armor, outfit, slimArms));
		// The picture is anchored at the box's bottom and centred across it; it gets a margin above and at the sides (the
		// size still follows the given box) so a helmet, a tilted head or a raised arm is not cut off at its edge.
		float scale = 0.97F * (y1 - y0) / 2.125F;
		int padX = (x1 - x0) * 3 / 4;
		int padY = (y1 - y0) / 4;
		g.skin(simple, texture, scale, pitch, yaw, -1.0625F, x0 - padX, y0 - padY, x1 + padX, y1);
	}

	/** Relaxed standing pose: arms swaying a little, as when breathing. */
	static void idle(PlayerModel m, float t) {
		m.rightArm.zRot = 0.06F + (float) Math.cos(t * 1.3) * 0.04F;
		m.leftArm.zRot = -m.rightArm.zRot;
		m.rightArm.xRot = (float) Math.sin(t * 1.1) * 0.06F;
		m.leftArm.xRot = -m.rightArm.xRot;
	}

	/**
	 * Called while the game draws a figure's body into its picture: draws the figure's armor and cosmetics, posed like
	 * the body, into the same buffers. Does nothing for models that are not Sky Visuals figures.
	 */
	public static void renderExtras(Model.Simple model, PoseStack pose, SubmitNodeCollector buffers) {
		Worn worn = WORN.get(model);
		if (worn == null) return;
		PlayerModel body = worn.body();
		if (worn.outfit() != null) outfit(body, worn.outfit(), chestplate(worn.armor()), pose, buffers);
		if (worn.armor() != null) armor(body, worn, pose, buffers);
	}

	/** True when the figure wears a chestplate. */
	private static boolean chestplate(Armor a) {
		if (a == null) return false;
		for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == EquipmentSlot.CHEST) return a.size()[i] > 0.01F;
		return false;
	}

	private static void outfit(PlayerModel body, Outfit o, boolean armor, PoseStack pose, SubmitNodeCollector buffers) {
		var sink = dev.skyvisuals.cosmetics.CosmeticRender.Sink.of(buffers);
		int light = 15728880;
		Identifier cape = dev.skyvisuals.cosmetics.Cosmetics.capeTexture(o.cape());
		if (cape != null) {
			dev.skyvisuals.cosmetics.CosmeticRender.cape(sink, pose, body.body, cape, dev.skyvisuals.cosmetics.Cosmetics.capeTextureSize(o.cape()),
				dev.skyvisuals.cosmetics.CosmeticRender.restingCape(o.time() / 20F), false, light);
		}
		if (o.wings() != null && dev.skyvisuals.cosmetics.Cosmetics.WINGS.contains(o.wings()) && !"NONE".equals(o.wings())) {
			dev.skyvisuals.cosmetics.CosmeticRender.wings(sink, pose, body.body, o.wings(), o.wingSize(), o.wingSpeed(), o.wingsGlow(),
				0, dev.skyvisuals.cosmetics.CosmeticRender.wingFold(false, false, false, false), o.time(), light);
		}
		if (o.halo()) dev.skyvisuals.cosmetics.CosmeticRender.halo(sink, pose, body.head, o.time());
		for (String id : new String[] {o.hat(), o.back(), o.shoulder()}) dev.skyvisuals.cosmetics.CosmeticRender.accessory(sink, pose, body, id, o.time(), 0, 0, armor, light);
	}

	private static void armor(PlayerModel body, Worn worn, PoseStack pose, SubmitNodeCollector buffers) {
		if (wideArmor == null) {
			var models = Minecraft.getInstance().getEntityModels();
			wideArmor = ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, models, HumanoidModel::new);
			slimArmor = ArmorModelSet.bake(ModelLayers.PLAYER_SLIM_ARMOR, models, HumanoidModel::new);
		}
		Armor a = worn.armor();
		ArmorModelSet<HumanoidModel<?>> set = worn.slim() ? slimArmor : wideArmor;
		for (int i = 0; i < SLOTS.length; i++) {
			float size = a.size()[i];
			if (size <= 0.01F) continue;
			HumanoidModel<?> m = set.get(SLOTS[i]);
			copy(body.head, m.head, size);
			copy(body.hat, m.hat, size);
			copy(body.body, m.body, size);
			copy(body.rightArm, m.rightArm, size);
			copy(body.leftArm, m.leftArm, size);
			copy(body.rightLeg, m.rightLeg, size);
			copy(body.leftLeg, m.leftLeg, size);
			if (SLOTS[i] == EquipmentSlot.HEAD) {
				head(body, a.headHash(), size, pose, buffers);
				continue;
			}
			int color = SLOTS[i] == EquipmentSlot.CHEST ? a.chest() : SLOTS[i] == EquipmentSlot.LEGS ? a.legs() : a.boots();
			String layer = SLOTS[i] == EquipmentSlot.LEGS ? "humanoid_leggings" : "humanoid";
			part(buffers, m.root(), pose, RenderTypes.armorCutoutNoCull(equipment(layer, "leather")), color);
		}
	}

	/** A model part at full brightness, tinted; drawn when the picture is flushed, right after this figure. */
	private static void part(SubmitNodeCollector buffers, ModelPart part, PoseStack pose, RenderType type, int color) {
		buffers.submitCustomGeometry(pose, type, (p, buffer) -> {
			PoseStack stack = new PoseStack();
			stack.last().set(p);
			part.render(stack, buffer, 15728880, OverlayTexture.NO_OVERLAY, color);
		});
	}

	private static Identifier equipment(String layer, String name) {
		return Identifier.withDefaultNamespace("textures/entity/equipment/" + layer + "/" + name + ".png");
	}

	/**
	 * A player-head helmet, drawn like the game draws a worn head: the player-head item model (head plus its thin outer
	 * layer) on the head's pose, 1.1875 times the head's size. Nothing is drawn until the texture has downloaded.
	 */
	private static void head(PlayerModel body, String hash, float size, PoseStack pose, SubmitNodeCollector buffers) {
		if (hash == null) return;
		Identifier tex = headTexture(hash);
		if (tex == null) return;
		if (skull == null) skull = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_HEAD);
		pose.pushPose();
		body.head.translateAndRotate(pose);
		float s = 1.1875F * size;
		pose.scale(s, s, s);
		part(buffers, skull, pose, RenderTypes.entityTranslucent(tex), -1);
		pose.popPose();
	}

	/** The skin of a head texture on textures.minecraft.net, loaded once through the game's skin loader; null until ready. */
	static Identifier headTexture(String hash) {
		var future = HEADS.computeIfAbsent(hash, h -> {
			String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + h + "\"}}}";
			String value = java.util.Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
			var props = com.google.common.collect.LinkedHashMultimap.<String, com.mojang.authlib.properties.Property>create();
			props.put("textures", new com.mojang.authlib.properties.Property("textures", value));
			var profile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(h.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
				"SkyVisualsHead", new com.mojang.authlib.properties.PropertyMap(props));
			return Minecraft.getInstance().getSkinManager().get(profile);
		});
		return future.getNow(java.util.Optional.empty()).map(s -> s.body().texturePath()).orElse(null);
	}

	private static void copy(ModelPart from, ModelPart to, float size) {
		to.loadPose(from.storePose());
		to.xScale = size;
		to.yScale = size;
		to.zScale = size;
	}
}

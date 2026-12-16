package dev.skyvisuals.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.minecraft.UserApiService.UserProperties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/**
 * The parts of {@link Minecraft} that belong to the signed-in account, so the account switcher can replace them
 * (they are set once in the constructor). Target class: {@link Minecraft} (26.2).
 */
@Mixin(Minecraft.class)
public interface MinecraftAccountAccessor {
	@Mutable
	@Accessor("user")
	void skyvisuals$setUser(User user);

	@Mutable
	@Accessor("profileFuture")
	void skyvisuals$setProfileFuture(CompletableFuture<ProfileResult> future);

	@Mutable
	@Accessor("userApiService")
	void skyvisuals$setUserApiService(UserApiService service);

	@Mutable
	@Accessor("userPropertiesFuture")
	void skyvisuals$setUserPropertiesFuture(CompletableFuture<UserProperties> future);

	@Mutable
	@Accessor("profileKeyPairManager")
	void skyvisuals$setProfileKeyPairManager(ProfileKeyPairManager manager);

	@Accessor("reportingContext")
	void skyvisuals$setReportingContext(ReportingContext context);
}

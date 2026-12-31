package dev.terraflux.fabric;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.fabric.SurvivalNoticeState.Hint;
import dev.terraflux.fabric.SurvivalNoticeState.Message;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.UUID;

/** Server-thread only. Remember hints across reconnects, but never retain a player or level. */
public final class SurvivalNotices {
	private static final LinkedHashMap<UUID, SurvivalNoticeState> SESSION = new LinkedHashMap<>();

	private SurvivalNotices() {}

	private static SurvivalNoticeState of(ServerPlayer player) {
		UUID id = player.getUUID();
		SurvivalNoticeState notices = SESSION.get(id);
		if (notices == null) notices = new SurvivalNoticeState();
		SESSION.putLast(id, notices);
		if (SESSION.size() > 4096) SESSION.pollFirstEntry();
		return notices;
	}

	static void reset() {
		SESSION.clear();
	}

	static void disconnect(ServerPlayer player) {
		SurvivalNoticeState notices = SESSION.get(player.getUUID());
		if (notices == null) return;
		notices.disconnect();
		if (!notices.hasSeenHints()) SESSION.remove(player.getUUID());
	}

	static void seasonAnnounced(ServerPlayer player) {
		of(player).seasonAnnounced(player.serverLevel().getGameTime());
	}

	public static void roofHint(ServerPlayer player, TerraFluxConfig config) {
		hint(player, Hint.ROOF, config);
	}

	public static void thinIceHint(ServerPlayer player, TerraFluxConfig config) {
		hint(player, Hint.THIN_ICE, config);
	}

	private static void hint(ServerPlayer player, Hint hint, TerraFluxConfig config) {
		if (!eligible(player, config)) return;
		display(player, of(player).hint(hint, player.serverLevel().getGameTime(), config.roofSupportRadius));
	}

	private static boolean eligible(ServerPlayer player, TerraFluxConfig config) {
		return config.survivalHintsEnabled && player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private static void display(ServerPlayer player, Message message) {
		if (message != null) player.displayClientMessage(Component.translatable(message.key(), message.arguments()), true);
	}

	public static void tick(ServerPlayer player, TerraFluxConfig config, boolean localBlizzard, boolean exposed) {
		SurvivalNoticeState notices = SESSION.get(player.getUUID());
		if (!eligible(player, config)) {
			if (notices != null) notices.clearSurvival();
			return;
		}
		if (notices == null && !exposed) return;
		if (notices == null) notices = of(player);
		display(player, notices.tick(player.serverLevel().getGameTime(), localBlizzard, exposed, config.roofSupportRadius));
	}
}

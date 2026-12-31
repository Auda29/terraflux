package dev.terraflux.fabric.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.ecology.LeafCycleModel;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.LocalClimate;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.DormantFoliageData;
import dev.terraflux.fabric.data.MeltwaterData;
import dev.terraflux.fabric.data.SnowpackData;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import dev.terraflux.fabric.ecology.Moisture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

public final class TerraFluxCommands {
	private static final SuggestionProvider<CommandSourceStack> SEASON_SUGGESTIONS =
			(ctx, builder) -> SharedSuggestionProvider.suggest(
					Stream.concat(Stream.of(Season.values()).map(Season::id), Stream.of("frühling", "fruehling", "sommer", "herbst", "fall")),
					builder
			);

	private TerraFluxCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("terraflux")
				.executes(ctx -> showStatus(ctx.getSource()))
				.then(Commands.literal("reload").requires(src -> src.hasPermission(2))
						.executes(ctx -> reload(ctx.getSource())))
				.then(Commands.literal("help").executes(ctx -> showHelp(ctx.getSource())))
				.then(Commands.literal("status").executes(ctx -> showStatus(ctx.getSource())))
				.then(Commands.literal("inspect").executes(ctx -> inspect(ctx.getSource())))
				.then(Commands.literal("temp").executes(ctx -> showTemperature(ctx.getSource())))
				.then(Commands.literal("season")
						.requires(src -> src.hasPermission(2))
						.then(Commands.literal("set")
								.then(Commands.argument("season", StringArgumentType.greedyString())
										.suggests(SEASON_SUGGESTIONS)
										.executes(ctx -> setSeason(
												ctx.getSource(),
												StringArgumentType.getString(ctx, "season")
										)))))
				.then(Commands.literal("wind")
						.requires(src -> src.hasPermission(2))
						.then(Commands.literal("set")
								.then(Commands.argument("angle", DoubleArgumentType.doubleArg(0.0, 360.0))
										.then(Commands.argument("speed", DoubleArgumentType.doubleArg(0.0, 1.0))
												.executes(ctx -> setWind(
														ctx.getSource(),
														DoubleArgumentType.getDouble(ctx, "angle"),
														DoubleArgumentType.getDouble(ctx, "speed")
												)))))
						.then(Commands.literal("auto").executes(ctx -> resetWind(ctx.getSource()))))
		);
	}

	private static int showHelp(CommandSourceStack source) {
		for (Season season : Season.values()) {
			source.sendSuccess(() -> Component.translatable("command.terraflux.help." + season.id()), false);
		}
		return 1;
	}

	private static int reload(CommandSourceStack source) {
		int previousDays = TerraFluxConfigManager.get().seasonLengthDays;
		if (!TerraFluxConfigManager.reload()) {
			source.sendFailure(Component.translatable("command.terraflux.reload.failed"));
			return 0;
		}
		TerraFluxMod.broadcastClimate(source.getServer());
		source.sendSuccess(() -> Component.translatable("command.terraflux.reload.success"), true);
		TerraFluxConfig config = TerraFluxConfigManager.get();
		if (config.seasonLengthDays != previousDays) {
			ServerLevel overworld = source.getServer().overworld();
			TerraFluxMod.syncAnnouncedSeason(overworld, config);
			SeasonClock.Snapshot season = TerraFluxWorldData.get(overworld).getSeasonSnapshot(overworld, config);
			source.sendSuccess(() -> Component.translatable("command.terraflux.reload.calendar",
					seasonName(season.season()), season.dayInSeason(), season.daysPerSeason()), false);
		}
		return 1;
	}

	private static int showStatus(CommandSourceStack source) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		SeasonClock.Snapshot season = data.getSeasonSnapshot(overworld, config);
		WindState wind = data.getWindState(overworld);
		Component local;
		if (!source.isPlayer() || source.getLevel() != overworld) {
			local = Component.translatable("command.terraflux.overworld");
		} else if (!LocalClimate.loaded(overworld, BlockPos.containing(source.getPosition()))) {
			local = Component.translatable("command.terraflux.status.unloaded");
		} else {
			var temp = evaluateAtSource(source, season, config);
			local = Component.translatable("command.terraflux.status.local", decimal(temp.total()), climateBand(temp, season.season()));
		}
		source.sendSuccess(() -> Component.translatable("command.terraflux.status",
				season.yearNumber(), seasonName(season.season()), season.dayInSeason(), season.daysPerSeason(),
				Math.round(season.seasonProgress() * 100),
				Component.translatable("command.terraflux.wind." + wind.cardinalLabel().toLowerCase(Locale.ROOT)),
				Math.round(wind.angleDegrees()), decimal(wind.speed()),
				wind.manualOverride() ? Component.translatable("command.terraflux.wind.manual") : Component.empty(),
				local), false);
		return 1;
	}

	private static int inspect(CommandSourceStack source) {
		ServerLevel level = source.getServer().overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		BlockPos pos = BlockPos.containing(source.getPosition());
		DormantFoliageData data = DormantFoliageData.get(level);
		boolean local = source.isPlayer() && source.getLevel() == level && LocalClimate.loaded(level, pos);
		if (local) {
			var season = TerraFluxWorldData.get(level).getSeasonSnapshot(level, config);
			var temp = evaluateAtSource(source, season, config);
			ChunkPos chunk = new ChunkPos(pos);
			String phase = LeafCycleModel.shouldShed(temp.total(), season.yearProgress()) ? "shedding"
					: LeafCycleModel.shouldRegrow(temp.total(), season.yearProgress()) ? "regrowth" : "stable";
			source.sendSuccess(() -> Component.translatable("command.terraflux.inspect.local",
					chunk.toString(), decimal(temp.total()), climateBand(temp, season.season()),
					Component.translatable("command.terraflux.foliage." + phase), data.count(chunk.toLong()),
					yesNo(Moisture.nearby(level, pos.below(), config.waterMoistureRadius)),
					yesNo(LocalClimate.directSunlight(level, pos))), false);
		} else {
			source.sendSuccess(() -> Component.translatableWithFallback("command.terraflux.inspect.unavailable",
					"[TerraFlux] Local readings require a player in loaded Overworld chunks."), false);
		}
		Component intensity = local ? blizzardReading(source, pos, LocalClimate.blizzard(level, pos, config))
				: Component.literal("—");
		source.sendSuccess(() -> Component.translatableWithFallback("command.terraflux.inspect.global",
				"[TerraFlux] Overworld | Local blizzard %s | Queues: avalanches %s, water %s | "
						+ "Meltwater sources %s/%s | Seasonal snow blocks %s/%s | Dormant leaves %s/%s",
				intensity, TerraFluxMod.WINTER.queued(), TerraFluxMod.WATER.size(),
				MeltwaterData.get(level).size(), MeltwaterData.CAP, SnowpackData.get(level).size(), SnowpackData.CAP,
				data.size(), DormantFoliageData.MAX_LEAVES), false);
		return 1;
	}

	private static Component blizzardReading(CommandSourceStack source, BlockPos pos, double blizzard) {
		String value = decimal(blizzard);
		if (blizzard > 0 && source.getEntity() instanceof ServerPlayer player) {
			if (source.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > player.getEyeY()) {
				return Component.translatableWithFallback("command.terraflux.inspect.sheltered", "%s (sheltered)", value);
			}
			if (!player.isSpectator() && !player.canFreeze()) {
				return Component.translatableWithFallback("command.terraflux.inspect.leather", "%s (leather armor)", value);
			}
		}
		return Component.literal(value);
	}

	private static int showTemperature(CommandSourceStack source) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		if (source.getLevel() != overworld) {
			source.sendFailure(Component.translatable("command.terraflux.overworld.only"));
			return 0;
		}
		SeasonClock.Snapshot season = TerraFluxWorldData.get(overworld).getSeasonSnapshot(overworld, config);
		BlockPos pos = BlockPos.containing(source.getPosition());
		if (!LocalClimate.loaded(overworld, pos)) {
			source.sendFailure(Component.translatable("command.terraflux.unloaded"));
			return 0;
		}
		TemperatureModel.Breakdown temp = evaluateAtSource(source, season, config);
		source.sendSuccess(() -> Component.translatable("command.terraflux.temp",
				pos.getX(), pos.getY(), pos.getZ(), decimal(temp.total()), decimal(temp.biomeBase()),
				signed(temp.seasonalDelta()), signed(temp.altitudeDelta()), signed(temp.weatherDelta()),
				signed(temp.thermalBonus()), climateBand(temp, season.season())), false);
		return 1;
	}

	private static int setSeason(CommandSourceStack source, String seasonInput) {
		Optional<Season> parsed = Season.byName(seasonInput);
		if (parsed.isEmpty()) {
			source.sendFailure(Component.translatable("command.terraflux.season.unknown", seasonInput));
			return 0;
		}
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		data.setSeason(overworld, parsed.get(), config);
		TerraFluxMod.announceSeason(overworld, config);
		TerraFluxMod.broadcastClimate(source.getServer());

		source.sendSuccess(() -> Component.translatable("command.terraflux.season.set", seasonName(parsed.get())), true);
		return 1;
	}

	private static int setWind(CommandSourceStack source, double angle, double speed) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		data.setWindOverride(angle, speed);
		TerraFluxMod.broadcastClimate(source.getServer());

		source.sendSuccess(() -> Component.translatable("command.terraflux.wind.set",
				Math.round(angle), decimal(speed)), true);
		return 1;
	}

	private static int resetWind(CommandSourceStack source) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		data.clearWindOverride();
		TerraFluxMod.broadcastClimate(source.getServer());

		source.sendSuccess(() -> Component.translatable("command.terraflux.wind.auto"), true);
		return 1;
	}

	private static Component climateBand(TemperatureModel.Breakdown temp, Season season) {
		String band;
		if (TemperatureModel.isFreezing(temp.total())) band = "freezing";
		else if (TemperatureModel.isSummerDroughtZone(temp.total() - temp.thermalBonus())) band = season == Season.SUMMER ? "drought" : "hot";
		else band = TemperatureModel.isAutumnFoliageZone(temp.total()) ? "cool" : "temperate";
		return Component.translatable("command.terraflux.band." + band);
	}

	private static Component seasonName(Season season) {
		return Component.translatable("season.terraflux." + season.id());
	}

	private static Component yesNo(boolean value) {
		return Component.translatable(value ? "command.terraflux.yes" : "command.terraflux.no");
	}

	private static String decimal(double value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}

	private static String signed(double value) {
		return String.format(Locale.ROOT, "%+.2f", value);
	}

	private static TemperatureModel.Breakdown evaluateAtSource(
			CommandSourceStack source,
			SeasonClock.Snapshot season,
			TerraFluxConfig config
	) {
		ServerLevel level = source.getLevel();
		BlockPos pos = BlockPos.containing(source.getPosition());
		return LocalClimate.breakdown(level, pos, season.yearProgress(), config);
	}
}

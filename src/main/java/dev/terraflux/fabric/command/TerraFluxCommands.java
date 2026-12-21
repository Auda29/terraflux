package dev.terraflux.fabric.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.season.TemperatureModel;
import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.TerraFluxMod;
import dev.terraflux.fabric.config.TerraFluxConfigManager;
import dev.terraflux.fabric.data.TerraFluxWorldData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public final class TerraFluxCommands {
	private static final SuggestionProvider<CommandSourceStack> SEASON_SUGGESTIONS =
			(ctx, builder) -> SharedSuggestionProvider.suggest(
					Arrays.stream(Season.values()).map(Season::id),
					builder
			);

	private TerraFluxCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("terraflux")
				.then(Commands.literal("status").executes(ctx -> showStatus(ctx.getSource())))
				.then(Commands.literal("temp").executes(ctx -> showTemperature(ctx.getSource())))
				.then(Commands.literal("season")
						.requires(src -> src.hasPermission(2))
						.then(Commands.literal("set")
								.then(Commands.argument("season", StringArgumentType.word())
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

	private static int showStatus(CommandSourceStack source) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);

		SeasonClock.Snapshot season = data.getSeasonSnapshot(overworld, config);
		WindState wind = data.getWindState(overworld);
		TemperatureModel.Breakdown temp = evaluateAtSource(source, season, config);

		source.sendSuccess(() -> Component.literal(String.format(
				Locale.ROOT,
				"[TerraFlux] Year %d | %s (Day %d/%d, %.0f%%) | Wind: %s (%.0f°, speed %.2f%s) | Local Temp: %.2f",
				season.yearNumber(),
				season.season().displayName(),
				season.dayInSeason(),
				season.daysPerSeason(),
				season.seasonProgress() * 100.0,
				wind.cardinalLabel(),
				wind.angleDegrees(),
				wind.speed(),
				wind.manualOverride() ? " manual" : "",
				temp.total()
		)), false);
		return 1;
	}

	private static int showTemperature(CommandSourceStack source) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		SeasonClock.Snapshot season = data.getSeasonSnapshot(overworld, config);

		BlockPos pos = BlockPos.containing(source.getPosition());
		TemperatureModel.Breakdown temp = evaluateAtSource(source, season, config);

		source.sendSuccess(() -> Component.literal(String.format(
				Locale.ROOT,
				"[TerraFlux] Temp @ (%d, %d, %d) = %.2f (biome %.2f, season %+.2f, alt %+.2f, weather %+.2f, heat %+.2f) [%s]",
				pos.getX(), pos.getY(), pos.getZ(),
				temp.total(),
				temp.biomeBase(),
				temp.seasonalDelta(),
				temp.altitudeDelta(),
				temp.weatherDelta(),
				temp.thermalBonus(),
				TemperatureModel.isFreezing(temp.total()) ? "FREEZING"
						: TemperatureModel.isSummerDroughtZone(temp.total()) ? "DROUGHT"
						: TemperatureModel.isAutumnFoliageZone(temp.total()) ? "COOL/AUTUMN"
						: "TEMPERATE"
		)), false);
		return 1;
	}

	private static int setSeason(CommandSourceStack source, String seasonInput) {
		Optional<Season> parsed = Season.byName(seasonInput);
		if (parsed.isEmpty()) {
			source.sendFailure(Component.literal("[TerraFlux] Unknown season: " + seasonInput + " (use spring, summer, autumn, winter)"));
			return 0;
		}
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxConfig config = TerraFluxConfigManager.get();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		data.setSeason(overworld, parsed.get(), config);
		TerraFluxMod.broadcastClimate(source.getServer());

		source.sendSuccess(() -> Component.literal("[TerraFlux] Season set to " + parsed.get().displayName()), true);
		return 1;
	}

	private static int setWind(CommandSourceStack source, double angle, double speed) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		data.setWindOverride(angle, speed);
		TerraFluxMod.broadcastClimate(source.getServer());

		source.sendSuccess(() -> Component.literal(String.format(
				Locale.ROOT,
				"[TerraFlux] Wind override set: %.0f° @ speed %.2f",
				angle, speed
		)), true);
		return 1;
	}

	private static int resetWind(CommandSourceStack source) {
		ServerLevel overworld = source.getServer().overworld();
		TerraFluxWorldData data = TerraFluxWorldData.get(overworld);
		data.clearWindOverride();
		TerraFluxMod.broadcastClimate(source.getServer());

		source.sendSuccess(() -> Component.literal("[TerraFlux] Wind returned to automatic simulation"), true);
		return 1;
	}

	private static TemperatureModel.Breakdown evaluateAtSource(
			CommandSourceStack source,
			SeasonClock.Snapshot season,
			TerraFluxConfig config
	) {
		ServerLevel level = source.getLevel();
		BlockPos pos = BlockPos.containing(source.getPosition());
		double biomeBase = level.getBiome(pos).value().getBaseTemperature();
		return TemperatureModel.evaluate(
				biomeBase,
				season.yearProgress(),
				pos.getY(),
				level.getSeaLevel(),
				level.isRaining(),
				0.0,
				config
		);
	}
}

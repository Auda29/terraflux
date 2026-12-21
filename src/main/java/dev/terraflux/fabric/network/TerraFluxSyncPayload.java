package dev.terraflux.fabric.network;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.weather.WindState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TerraFluxSyncPayload(
		int seasonOrdinal,
		double yearProgress,
		int dayInSeason,
		int daysPerSeason,
		double windX,
		double windZ,
		double windSpeed,
		double windAngleDegrees,
		double seasonalAmplitude,
		double altitudeLapseRate,
		double blizzardTempThreshold,
		double blizzardWindThreshold,
		int waterMoistureRadius
) implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<TerraFluxSyncPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("terraflux", "climate_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TerraFluxSyncPayload> STREAM_CODEC =
			StreamCodec.ofMember(TerraFluxSyncPayload::write, TerraFluxSyncPayload::read);

	public static TerraFluxSyncPayload from(SeasonClock.Snapshot season, WindState wind, TerraFluxConfig config) {
		return new TerraFluxSyncPayload(
				season.season().ordinal(),
				season.yearProgress(),
				season.dayInSeason(),
				season.daysPerSeason(),
				wind.dirX(),
				wind.dirZ(),
				wind.speed(),
				wind.angleDegrees(),
				config.seasonalAmplitude,
				config.altitudeLapseRate,
				config.blizzardTempThreshold,
				config.blizzardWindThreshold,
				config.waterMoistureRadius
		);
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(seasonOrdinal);
		buf.writeDouble(yearProgress);
		buf.writeVarInt(dayInSeason);
		buf.writeVarInt(daysPerSeason);
		buf.writeDouble(windX);
		buf.writeDouble(windZ);
		buf.writeDouble(windSpeed);
		buf.writeDouble(windAngleDegrees);
		buf.writeDouble(seasonalAmplitude);
		buf.writeDouble(altitudeLapseRate);
		buf.writeDouble(blizzardTempThreshold);
		buf.writeDouble(blizzardWindThreshold);
		buf.writeVarInt(waterMoistureRadius);
	}

	private static TerraFluxSyncPayload read(RegistryFriendlyByteBuf buf) {
		return new TerraFluxSyncPayload(
				buf.readVarInt(),
				buf.readDouble(),
				buf.readVarInt(),
				buf.readVarInt(),
				buf.readDouble(),
				buf.readDouble(),
				buf.readDouble(),
				buf.readDouble(),
				buf.readDouble(),
				buf.readDouble(),
				buf.readDouble(),
				buf.readDouble(),
				buf.readVarInt()
		);
	}

	public Season season() {
		Season[] values = Season.values();
		return values[Math.max(0, Math.min(values.length - 1, seasonOrdinal))];
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

package dev.terraflux.fabric.data;

import dev.terraflux.core.config.TerraFluxConfig;
import dev.terraflux.core.season.Season;
import dev.terraflux.core.season.SeasonClock;
import dev.terraflux.core.weather.WindModel;
import dev.terraflux.core.weather.WindState;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Overworld-persisted climate state (season tick offset and optional manual wind override).
 */
public final class TerraFluxWorldData extends SavedData {
	private static final String DATA_NAME = "terraflux_climate";

	private static final SavedData.Factory<TerraFluxWorldData> FACTORY = new SavedData.Factory<>(
			TerraFluxWorldData::new,
			TerraFluxWorldData::load,
			null
	);

	private long seasonTickOffset = 0L;
	private boolean windOverrideActive = false;
	private double windOverrideAngle = 0.0;
	private double windOverrideSpeed = 0.5;

	public static TerraFluxWorldData get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	public static TerraFluxWorldData load(CompoundTag tag, HolderLookup.Provider registries) {
		TerraFluxWorldData data = new TerraFluxWorldData();
		data.seasonTickOffset = tag.getLong("seasonTickOffset");
		data.windOverrideActive = tag.getBoolean("windOverrideActive");
		data.normalizeWind(tag.getDouble("windOverrideAngle"), tag.getDouble("windOverrideSpeed"));
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putLong("seasonTickOffset", seasonTickOffset);
		tag.putBoolean("windOverrideActive", windOverrideActive);
		tag.putDouble("windOverrideAngle", windOverrideAngle);
		tag.putDouble("windOverrideSpeed", windOverrideSpeed);
		return tag;
	}

	public long climateTime(ServerLevel overworld) {
		return Math.max(0, overworld.getDayTime() + seasonTickOffset);
	}

	public SeasonClock.Snapshot getSeasonSnapshot(ServerLevel overworld, TerraFluxConfig config) {
		return SeasonClock.evaluate(overworld.getDayTime(), seasonTickOffset, config);
	}

	public void setSeason(ServerLevel overworld, Season targetSeason, TerraFluxConfig config) {
		this.seasonTickOffset = SeasonClock.computeOffsetForSeason(overworld.getDayTime(), targetSeason, config);
		setDirty();
	}

	public WindState getWindState(ServerLevel overworld) {
		if (windOverrideActive) {
			return WindState.fromAngleAndSpeed(windOverrideAngle, windOverrideSpeed, true);
		}
		return WindModel.evaluate(overworld.getDayTime(), overworld.isRaining(), overworld.isThundering());
	}

	public void setWindOverride(double angleDegrees, double speed) {
		this.windOverrideActive = true;
		normalizeWind(angleDegrees, speed);
		setDirty();
	}

	private void normalizeWind(double angle, double speed) {
		windOverrideAngle = Double.isFinite(angle) ? ((angle % 360.0) + 360.0) % 360.0 : 0.0;
		windOverrideSpeed = Double.isFinite(speed) ? Math.clamp(speed, 0.0, 1.0) : 0.5;
	}

	public void clearWindOverride() {
		this.windOverrideActive = false;
		setDirty();
	}
}

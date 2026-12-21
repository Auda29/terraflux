package dev.terraflux.core.weather;

import dev.terraflux.core.config.TerraFluxConfig;

/**
 * Smooth, slowly rotating wind field so snow drifts, leaf piles, and wildfires
 * maintain coherent direction across storms while still evolving over days.
 */
public final class WindModel {
	private WindModel() {
	}

	public static WindState evaluate(long worldTicks, boolean isRaining, boolean isThundering) {
		double days = (double) worldTicks / (double) TerraFluxConfig.TICKS_PER_DAY;
		// Slow multi-harmonic drift in direction (rotates gradually over multi-day cycles)
		double angleDegrees = (days * 18.0 + Math.sin(days * 0.45) * 55.0 + Math.cos(days * 0.17) * 35.0);

		double baseSpeed = 0.25 + 0.20 * (0.5 + 0.5 * Math.sin(days * 0.85 + 1.1));
		if (isThundering) {
			baseSpeed = Math.min(1.0, baseSpeed + 0.50);
		} else if (isRaining) {
			baseSpeed = Math.min(1.0, baseSpeed + 0.35);
		}

		return WindState.fromAngleAndSpeed(angleDegrees, baseSpeed, false);
	}
}

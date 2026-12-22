package dev.terraflux.core.layers;

import dev.terraflux.core.weather.WindState;

public final class LayerDriftRule {
	private LayerDriftRule() {
	}

	public record Step(int dx, int dz) {
	}

	/** Choose the nearest of eight neighbors. A blocked step leaves the layer in the windbreak. */
	public static Step downwind(WindState wind) {
		double angle = Math.round(Math.atan2(wind.dirZ(), wind.dirX()) * 4 / Math.PI) * Math.PI / 4;
		return new Step((int) Math.round(Math.cos(angle)), (int) Math.round(Math.sin(angle)));
	}

	public static boolean shouldDrift(WindState wind, double roll, boolean blocked) {
		return !blocked && roll < wind.speed();
	}

	public static boolean driftSnow(WindState wind, int layers, boolean roof, double roll) {
		return !roof && layers > 5 && wind.speed() >= 0.5 && roll < 0.18 * wind.speed();
	}

	public static boolean cushionsFall(int columnLayers) {
		return columnLayers >= 6;
	}
}

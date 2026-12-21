package dev.terraflux.core.weather;

/**
 * Immutable 2D global wind state used by leaf/snow drifting, blizzards, and wildfire spread.
 */
public record WindState(double dirX, double dirZ, double speed, double angleDegrees, boolean manualOverride) {
	public static WindState fromAngleAndSpeed(double angleDegrees, double speed, boolean manualOverride) {
		double normalizedAngle = ((angleDegrees % 360.0) + 360.0) % 360.0;
		double clampedSpeed = Math.max(0.0, Math.min(1.0, speed));
		double rad = Math.toRadians(normalizedAngle);
		return new WindState(Math.cos(rad), Math.sin(rad), clampedSpeed, normalizedAngle, manualOverride);
	}

	public String cardinalLabel() {
		String[] dirs = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};
		int idx = (int) Math.round(angleDegrees / 45.0) % 8;
		return dirs[idx];
	}
}

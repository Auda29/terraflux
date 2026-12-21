package dev.terraflux.core.season;

import java.util.Locale;
import java.util.Optional;

public enum Season {
	SPRING("spring", "Spring", 0.0),
	SUMMER("summer", "Summer", 0.25),
	AUTUMN("autumn", "Autumn", 0.50),
	WINTER("winter", "Winter", 0.75);

	private final String id;
	private final String displayName;
	private final double startProgress;

	Season(String id, String displayName, double startProgress) {
		this.id = id;
		this.displayName = displayName;
		this.startProgress = startProgress;
	}

	public String id() {
		return id;
	}

	public String displayName() {
		return displayName;
	}

	public double startProgress() {
		return startProgress;
	}

	public static Season fromYearProgress(double yearProgress) {
		double normalized = normalizeProgress(yearProgress);
		int index = Math.min(3, (int) Math.floor(normalized * 4.0));
		return values()[index];
	}

	public static double normalizeProgress(double progress) {
		double mod = progress % 1.0;
		return mod < 0.0 ? mod + 1.0 : mod;
	}

	public static Optional<Season> byName(String input) {
		if (input == null) {
			return Optional.empty();
		}
		String key = input.trim().toLowerCase(Locale.ROOT);
		if (key.equals("fall") || key.equals("herbst")) {
			return Optional.of(AUTUMN);
		}
		if (key.equals("fruehling") || key.equals("frühling")) {
			return Optional.of(SPRING);
		}
		if (key.equals("sommer")) {
			return Optional.of(SUMMER);
		}
		for (Season season : values()) {
			if (season.id.equals(key)) {
				return Optional.of(season);
			}
		}
		return Optional.empty();
	}
}

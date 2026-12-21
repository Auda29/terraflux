package dev.terraflux.core.thermal;

import dev.terraflux.core.season.TemperatureModel;

public final class SunShadowModel {
	private SunShadowModel() {}

	public record Sun(double sx, double sy, double sz) {
		public boolean daytime() {
			return sy > 0.12;
		}
	}

	public static Sun direction(long dayTime) {
		double angle = Math.floorMod(dayTime, 24000L) * Math.PI / 12000;
		double tilt = 0.38;
		double scale = Math.sqrt(1 - tilt * tilt);
		return new Sun(scale * Math.cos(angle), scale * Math.sin(angle), tilt);
	}

	public static double meltChance(double temperature, boolean spring, boolean sunlit) {
		if (TemperatureModel.isFreezing(temperature)) {
			return spring && sunlit && temperature >= 0.05 ? 0.35 : 0;
		}
		if (!spring) return sunlit ? 1.0 : 0.65;
		return sunlit ? 0.95 : 0.025;
	}

	@FunctionalInterface
	public interface Occlusion {
		boolean blocked(int x, int y, int z);
	}

	/** Traverse from the centre of the first air voxel. Distances are in blocks. */
	public static boolean visible(Sun sun, Occlusion occlusion) {
		if (!sun.daytime()) return false;
		int x = 0, y = 0, z = 0;
		double dx = Math.abs(1 / sun.sx), dy = 1 / sun.sy, dz = Math.abs(1 / sun.sz);
		double tx = dx / 2, ty = dy / 2, tz = dz / 2;
		while (!occlusion.blocked(x, y, z)) {
			double distance = Math.min(tx, Math.min(ty, tz));
			if (distance > 18) return true;
			if (tx == distance) {
				x += sun.sx > 0 ? 1 : -1;
				tx += dx;
			}
			if (ty == distance) {
				y++;
				ty += dy;
			}
			if (tz == distance) {
				z += sun.sz > 0 ? 1 : -1;
				tz += dz;
			}
		}
		return false;
	}
}

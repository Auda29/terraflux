package dev.terraflux.fabric.client.particle;

import dev.terraflux.core.weather.WindState;
import dev.terraflux.fabric.client.ClientClimateState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.Mth;

public final class FallingLeafParticle extends TextureSheetParticle {
	private static final int FADE_TICKS = 8;
	private final float phase = random.nextFloat() * Mth.TWO_PI;
	private final float flutterRate = 0.15F + random.nextFloat() * 0.1F;
	private final double fallSpeed = 0.03 + random.nextDouble() * 0.025;

	private FallingLeafParticle(ClientLevel level, double x, double y, double z, ColorParticleOption color, SpriteSet sprites) {
		super(level, x, y, z);
		pickSprite(sprites);
		setColor(color.getRed(), color.getGreen(), color.getBlue());
		lifetime = random.nextIntBetweenInclusive(45, 80);
		quadSize = 0.07F + random.nextFloat() * 0.045F;
		roll = oRoll = phase + 0.45F * Mth.sin(phase);
		yd = -0.03;
	}

	@Override
	public void tick() {
		xo = x;
		yo = y;
		zo = z;
		oRoll = roll;
		if (++age >= lifetime) {
			remove();
			return;
		}
		if (!onGround) {
			WindState wind = ClientClimateState.wind();
			double drift = 0.08 * wind.speed();
			float angle = phase + age * flutterRate;
			xd = wind.dirX() * drift + 0.035 * Mth.sin(angle);
			zd = wind.dirZ() * drift + 0.025 * Mth.cos(angle);
			yd = Math.max(-fallSpeed, yd - 0.003);
			roll = phase + 0.45F * Mth.sin(angle);
			move(xd, yd, zd);
			if (onGround) lifetime = Math.min(lifetime, age + FADE_TICKS);
		}
		alpha = Math.min(1.0F, (lifetime - age) / (float) FADE_TICKS);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Provider(SpriteSet sprites) implements ParticleProvider<ColorParticleOption> {
		@Override
		public FallingLeafParticle createParticle(ColorParticleOption color, ClientLevel level, double x, double y,
												  double z, double dx, double dy, double dz) {
			return new FallingLeafParticle(level, x, y, z, color, sprites);
		}
	}
}

package net.revilodev.aura.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;

import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class AegisOrbParticle extends SingleQuadParticle {
    private AegisOrbParticle(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed, sprites.get(0, 1));
        this.friction = 1.0F;
        this.gravity = 0.0F;
        this.lifetime = 1;
        this.quadSize = 0.28F;
        this.setAlpha(0.95F);
        this.setSpriteFromAge(sprites);
    }


    protected SingleQuadParticle.Layer getLayer() { return SingleQuadParticle.Layer.TRANSLUCENT; }


    public int getLightColor(float partialTick) { return 0xF000F0; }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public Provider(SpriteSet sprites) { this.sprites = sprites; }
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, net.minecraft.util.RandomSource random) {
            return new AegisOrbParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, sprites);
        }
    }
}

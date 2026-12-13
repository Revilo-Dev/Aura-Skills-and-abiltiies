package net.revilodev.aura.client.particle;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

public abstract class GlowingParticle extends SingleQuadParticle {
    private static final float GLOW_SCALE = 2.3F;
    private static final float GLOW_ALPHA = 0.16F;

    protected GlowingParticle(ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed,
                              double zSpeed, TextureAtlasSprite sprite) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed, sprite);
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public void extract(QuadParticleRenderState renderState, Camera camera, float partialTick) {
        float size = this.quadSize;
        float alpha = this.alpha;
        this.quadSize = size * GLOW_SCALE;
        this.alpha = alpha * GLOW_ALPHA;
        super.extract(renderState, camera, partialTick);
        this.quadSize = size;
        this.alpha = alpha;
        super.extract(renderState, camera, partialTick);
    }
}

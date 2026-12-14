package net.revilodev.aura.client.abilities;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.revilodev.aura.CodexMod;
import net.revilodev.aura.abilities.AbilityElement;
import net.revilodev.aura.entity.projectile.BurstCubeProjectile;

public final class BurstCubeProjectileRenderer extends EntityRenderer<BurstCubeProjectile, BurstCubeProjectileRenderer.State> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(CodexMod.MOD_ID, "textures/gui/abilities/fire.png");
    private static final RenderType RENDER_TYPE = RenderType.create(
            "aura_burst_cube",
            RenderSetup.builder(RenderPipelines.ENTITY_TRANSLUCENT).withTexture("Sampler0", TEXTURE).useLightmap().useOverlay().createRenderSetup());
    private static final float HALF = 3.0F / 32.0F;

    public BurstCubeProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BurstCubeProjectile entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        AbilityElement element = entity.element();
        state.r = 1.0F;
        state.g = 1.0F;
        state.b = 1.0F;
        if (element == AbilityElement.FIRE) {
            state.r = entity.finalForm() ? 0.2F : 1.0F;
            state.g = entity.finalForm() ? 0.75F : 0.45F;
            state.b = entity.finalForm() ? 1.0F : 0.1F;
        } else if (element == AbilityElement.ICE) {
            state.r = 0.35F;
            state.g = 0.7F;
            state.b = 1.0F;
        } else if (element == AbilityElement.POISON) {
            state.r = entity.finalForm() ? 0.65F : 0.35F;
            state.g = entity.finalForm() ? 0.2F : 1.0F;
            state.b = entity.finalForm() ? 1.0F : 0.35F;
        } else if (element == AbilityElement.LIGHTNING) {
            state.r = entity.finalForm() ? 0.55F : 0.55F;
            state.g = entity.finalForm() ? 0.25F : 0.8F;
            state.b = 1.0F;
        } else if (element == AbilityElement.BLOOD) {
            state.r = 0.75F;
            state.g = 0.05F;
            state.b = 0.1F;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, RENDER_TYPE, (pose, consumer) -> addCube(consumer, pose, state.r, state.g, state.b));
    }

    private static void addCube(VertexConsumer consumer, PoseStack.Pose pose, float r, float g, float b) {
        addQuad(consumer, pose, -HALF, -HALF, HALF, HALF, -HALF, HALF, HALF, HALF, HALF, -HALF, HALF, HALF, r, g, b);
        addQuad(consumer, pose, HALF, -HALF, -HALF, -HALF, -HALF, -HALF, -HALF, HALF, -HALF, HALF, HALF, -HALF, r, g, b);
        addQuad(consumer, pose, -HALF, -HALF, -HALF, -HALF, -HALF, HALF, -HALF, HALF, HALF, -HALF, HALF, -HALF, r, g, b);
        addQuad(consumer, pose, HALF, -HALF, HALF, HALF, -HALF, -HALF, HALF, HALF, -HALF, HALF, HALF, HALF, r, g, b);
        addQuad(consumer, pose, -HALF, HALF, HALF, HALF, HALF, HALF, HALF, HALF, -HALF, -HALF, HALF, -HALF, r, g, b);
        addQuad(consumer, pose, -HALF, -HALF, -HALF, HALF, -HALF, -HALF, HALF, -HALF, HALF, -HALF, -HALF, HALF, r, g, b);
    }

    private static void addQuad(VertexConsumer consumer, PoseStack.Pose pose,
                                float x1, float y1, float z1, float x2, float y2, float z2,
                                float x3, float y3, float z3, float x4, float y4, float z4,
                                float r, float g, float b) {
        addVertex(consumer, pose, x1, y1, z1, r, g, b);
        addVertex(consumer, pose, x2, y2, z2, r, g, b);
        addVertex(consumer, pose, x3, y3, z3, r, g, b);
        addVertex(consumer, pose, x4, y4, z4, r, g, b);
    }

    private static void addVertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z, float r, float g, float b) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, 1.0F)
                .setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
    }

    public static final class State extends EntityRenderState {
        private float r;
        private float g;
        private float b;
    }
}

package net.revilodev.aura.client.soul;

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
import net.revilodev.aura.soul.SoulOrb;
import org.joml.Vector3f;

public final class SoulOrbRenderer extends EntityRenderer<SoulOrb, SoulOrbRenderer.State> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("aura", "orb.png");
    private static final RenderType RENDER_TYPE = RenderType.create(
            "aura_soul_orb",
            RenderSetup.builder(RenderPipelines.ENTITY_TRANSLUCENT).withTexture("Sampler0", TEXTURE).useLightmap().useOverlay().createRenderSetup());

    public SoulOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.15F;
        shadowStrength = 0.75F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SoulOrb entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.icon = entity.getIcon();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        collector.submitCustomGeometry(poseStack, RENDER_TYPE, (pose, consumer) -> {
            int icon = state.icon;
            float u0 = (icon % 4 * 16) / 64.0F;
            float u1 = (icon % 4 * 16 + 16) / 64.0F;
            float v0 = (icon / 4 * 16) / 64.0F;
            float v1 = (icon / 4 * 16 + 16) / 64.0F;
            addVertex(consumer, pose, -0.15F, -0.075F, u0, v1);
            addVertex(consumer, pose, 0.15F, -0.075F, u1, v1);
            addVertex(consumer, pose, 0.15F, 0.225F, u1, v0);
            addVertex(consumer, pose, -0.15F, 0.225F, u0, v0);
        });
    }

    private static void addVertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float u, float v) {
        Vector3f position = pose.pose().transformPosition(x, y, 0.0F, new Vector3f());
        Vector3f normal = pose.transformNormal(0.0F, 0.0F, 1.0F, new Vector3f());
        consumer.addVertex(position.x(), position.y(), position.z(),
                0xFFFFFFFF, u, v, OverlayTexture.NO_OVERLAY, 0xF000F0,
                normal.x(), normal.y(), normal.z());
    }

    public static final class State extends EntityRenderState {
        private int icon;
    }
}

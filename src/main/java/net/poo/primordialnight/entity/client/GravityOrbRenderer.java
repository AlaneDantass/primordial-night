package net.poo.primordialnight.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.poo.primordialnight.entity.custom.GravityOrbProjectileEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renderer do GravityOrbProjectileEntity (Esfera de Gravidade da fase 2).
 * Desenha um sprite que sempre fica de frente para a câmera (billboard), como a bola de fogo
 * do Ender Dragon, usando a textura roxa dela que já existe no Minecraft.
 *
 * Responsible: Dev 2 / Dev 3
 * OOP Concepts:
 * - Inheritance: extends EntityRenderer<GravityOrbProjectileEntity>
 * - Polymorphism: @Override render(), getTextureLocation(), getBlockLightLevel()
 *
 * Reference: Minecraft 1.20.1 DragonFireballRenderer
 */
public class GravityOrbRenderer extends EntityRenderer<GravityOrbProjectileEntity> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/enderdragon/dragon_fireball.png");
    private static final RenderType RENDER_TYPE = RenderType.entityCutoutNoCull(TEXTURE);
    private static final float ORB_SCALE = 1.5F;

    public GravityOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected int getBlockLightLevel(GravityOrbProjectileEntity entity, BlockPos pos) {
        return 15; // o orbe brilha sozinho, mesmo no escuro
    }

    @Override
    public void render(GravityOrbProjectileEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.scale(ORB_SCALE, ORB_SCALE, ORB_SCALE);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));

        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix4f = pose.pose();
        Matrix3f matrix3f = pose.normal();
        VertexConsumer vertexConsumer = buffer.getBuffer(RENDER_TYPE);
        vertex(vertexConsumer, matrix4f, matrix3f, packedLight, 0.0F, 0, 0, 1);
        vertex(vertexConsumer, matrix4f, matrix3f, packedLight, 1.0F, 0, 1, 1);
        vertex(vertexConsumer, matrix4f, matrix3f, packedLight, 1.0F, 1, 1, 0);
        vertex(vertexConsumer, matrix4f, matrix3f, packedLight, 0.0F, 1, 0, 0);
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix4f, Matrix3f matrix3f, int packedLight,
                               float x, int y, int u, int v) {
        consumer.vertex(matrix4f, x - 0.5F, (float) y - 0.25F, 0.0F)
                .color(255, 255, 255, 255)
                .uv((float) u, (float) v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(packedLight)
                .normal(matrix3f, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(GravityOrbProjectileEntity entity) {
        return TEXTURE;
    }
}

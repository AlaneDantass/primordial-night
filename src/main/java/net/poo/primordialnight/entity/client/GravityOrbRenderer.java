package net.poo.primordialnight.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.custom.GravityOrbProjectileEntity;

/**
 * Renderer da Esfera de Gravidade (GravityOrbProjectileEntity) da fase 2.
 * Desenha o modelo 3D do Dev 3 girando com a animação GRAVITY_ORB_SPIN.
 * Sem um renderer registrado o jogo fecha quando o boss dispara o primeiro orbe.
 *
 * Responsible: Dev 2 / Dev 3
 * OOP Concepts:
 * - Inheritance: extends EntityRenderer<GravityOrbProjectileEntity>
 * - Composição: o renderer TEM UM GravityOrbModel
 * - Polymorphism: @Override render(), getTextureLocation(), getBlockLightLevel()
 */
public class GravityOrbRenderer extends EntityRenderer<GravityOrbProjectileEntity> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(PrimordialNightMod.MOD_ID, "textures/entity/gravity_orb.png");

    private final GravityOrbModel model;

    public GravityOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new GravityOrbModel(context.bakeLayer(ModModelLayers.GRAVITY_ORB_LAYER));
    }

    @Override
    protected int getBlockLightLevel(GravityOrbProjectileEntity entity, BlockPos pos) {
        return 15; // o orbe brilha sozinho, mesmo no escuro
    }

    @Override
    public void render(GravityOrbProjectileEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        // Mesmo ajuste que o LivingEntityRenderer faz: o Blockbench desenha de cabeça para baixo
        // e com o chão em y = 24 pixels. O +0.25 centraliza o orbe na caixa de colisão (0.5 bloco).
        poseStack.translate(0.0D, 0.25D, 0.0D);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0D, -1.501D, 0.0D);

        float ageInTicks = entity.tickCount + partialTicks;
        this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        this.model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(GravityOrbProjectileEntity entity) {
        return TEXTURE;
    }
}

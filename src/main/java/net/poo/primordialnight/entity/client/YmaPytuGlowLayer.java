package net.poo.primordialnight.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;

/**
 * Camada de brilho do Ymã-Pytũ: desenha o modelo de novo com RenderType.eyes (luz máxima, soma de cor),
 * usando uma textura preta onde só as fissuras, os olhos, as estrelas e a borda do vazio têm cor.
 * Na fase 2 troca para uma textura com o brilho violeta mais forte.
 *
 * OOP Concepts:
 * - Inheritance: extends RenderLayer (mesma ideia do EyesLayer do Enderman)
 * - Polymorphism: @Override render()
 */
public class YmaPytuGlowLayer extends RenderLayer<YmaPytuBossEntity, YmaPytuModel<YmaPytuBossEntity>> {

    private static final RenderType GLOW_PHASE_ONE = RenderType.eyes(
            new ResourceLocation(PrimordialNightMod.MOD_ID, "textures/entity/yma_pytu_v2_glow.png"));
    private static final RenderType GLOW_PHASE_TWO = RenderType.eyes(
            new ResourceLocation(PrimordialNightMod.MOD_ID, "textures/entity/yma_pytu_v2_glow_f2.png"));
    private static final int FULL_BRIGHT = 15728640;

    public YmaPytuGlowLayer(RenderLayerParent<YmaPytuBossEntity, YmaPytuModel<YmaPytuBossEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, YmaPytuBossEntity entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) {
            return;
        }
        RenderType glow = this.getParentModel().getLastTransformProgress() >= 0.5F ? GLOW_PHASE_TWO : GLOW_PHASE_ONE;
        VertexConsumer consumer = buffer.getBuffer(glow);
        this.getParentModel().renderToBuffer(poseStack, consumer, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}

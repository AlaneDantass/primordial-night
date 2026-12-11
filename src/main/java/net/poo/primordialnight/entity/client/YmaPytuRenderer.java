package net.poo.primordialnight.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;

/**
 * Client Renderer for Yma-Pytu.
 * Visual v2: corpo com yma_pytu_v2.png e uma camada de brilho (YmaPytuGlowLayer)
 * que fica mais forte quando o boss perde a forma na fase 2.
 *
 * Responsible: Dev 3
 * OOP Concepts:
 * - Inheritance: extends MobRenderer<YmaPytuBossEntity, YmaPytuModel<YmaPytuBossEntity>>
 * - Polymorphism: @Override getTextureLocation() & render()
 *
 * Reference Repository: Forge-Tutorial-1.20.X-29-attackAnimation (RhinoRenderer.java)
 */
public class YmaPytuRenderer extends MobRenderer<YmaPytuBossEntity, YmaPytuModel<YmaPytuBossEntity>> {

    // Visual v2: uma textura só para o corpo (a fase 2 muda a forma, não a pele).
    // A textura original do Dev 3 (yma_pytu_phase_one.png) continua em assets para referência.
    private static final ResourceLocation BODY_TEXTURE =
            new ResourceLocation(PrimordialNightMod.MOD_ID, "textures/entity/yma_pytu_v2.png");

    public YmaPytuRenderer(EntityRendererProvider.Context context) {
        super(context, new YmaPytuModel<>(context.bakeLayer(ModModelLayers.YMA_PYTU_LAYER)), 1.2F);
        // Fissuras, olhos, estrelas e a borda do vazio brilham no escuro
        this.addLayer(new YmaPytuGlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(YmaPytuBossEntity entity) {
        return BODY_TEXTURE;
    }

    /**
     * O Minecraft gira o corpo de lado quando um mob morre. Retornamos 0
     * para quem cuida da queda ser a animação YMA_PYTU_DEATH do Dev 3.
     */
    @Override
    protected float getFlipDegrees(YmaPytuBossEntity entity) {
        return 0.0F;
    }

    @Override
    public void render(YmaPytuBossEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}

package net.poo.primordialnight.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.poo.primordialnight.PrimordialNightMod;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;
import org.joml.Matrix4f;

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

    private static final float DEATH_RAYS_TICKS = 200.0F; //mesma duração da morte no YmaPytuBossEntity
    private static final float CHEST_HEIGHT = 2.75F; //altura do peito, de onde os raios saem
    private static final float HALF_SQRT_3 = (float) (Math.sqrt(3.0D) / 2.0D);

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
        // getOverlayCoords (estático) pinta de vermelho quando deathTime > 0: zeramos só durante o desenho do corpo
        int deathTime = entity.deathTime;
        entity.deathTime = 0;
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
        entity.deathTime = deathTime;

        if (deathTime > 0) {
            this.renderDeathRays(deathTime + partialTicks, poseStack, buffer);
        }
    }

    /** Leque de raios de luz da morte, igual ao do EnderDragonRenderer (1.20.1), saindo do peito do boss. */
    private void renderDeathRays(float deathTicks, PoseStack poseStack, MultiBufferSource buffer) {
        float progress = deathTicks / DEATH_RAYS_TICKS;
        float fade = Math.min(progress > 0.8F ? (progress - 0.8F) / 0.2F : 0.0F, 1.0F);
        RandomSource random = RandomSource.create(432L);
        VertexConsumer consumer = buffer.getBuffer(RenderType.lightning());

        poseStack.pushPose();
        poseStack.translate(0.0F, CHEST_HEIGHT, 0.0F);
        for (int i = 0; i < (progress + progress * progress) / 2.0F * 60.0F; ++i) {
            poseStack.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * 360.0F + progress * 90.0F));
            float length = random.nextFloat() * 20.0F + 5.0F + fade * 10.0F;
            float width = random.nextFloat() * 2.0F + 1.0F + fade * 2.0F;
            Matrix4f matrix = poseStack.last().pose();
            int alpha = (int) (255.0F * (1.0F - fade));

            rayCenter(consumer, matrix, alpha);
            rayEdge(consumer, matrix, -HALF_SQRT_3 * width, length, -0.5F * width);
            rayEdge(consumer, matrix, HALF_SQRT_3 * width, length, -0.5F * width);
            rayCenter(consumer, matrix, alpha);
            rayEdge(consumer, matrix, HALF_SQRT_3 * width, length, -0.5F * width);
            rayEdge(consumer, matrix, 0.0F, length, width);
            rayCenter(consumer, matrix, alpha);
            rayEdge(consumer, matrix, 0.0F, length, width);
            rayEdge(consumer, matrix, -HALF_SQRT_3 * width, length, -0.5F * width);
        }
        poseStack.popPose();
    }

    private static void rayCenter(VertexConsumer consumer, Matrix4f matrix, int alpha) {
        consumer.vertex(matrix, 0.0F, 0.0F, 0.0F).color(255, 255, 255, alpha).endVertex();
    }

    private static void rayEdge(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z) {
        consumer.vertex(matrix, x, y, z).color(160, 0, 255, 0).endVertex();
    }
}

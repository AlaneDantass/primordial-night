package net.poo.primordialnight.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.poo.primordialnight.entity.custom.GravityOrbProjectileEntity;

/**
 * Modelo 3D da Esfera de Gravidade (três cubos girando dentro de dois anéis),
 * exportado do Blockbench pelo Dev 3 (blockbench/gravity_orb.bbmodel, textura 64x64).
 *
 * Responsible: Dev 3
 * OOP Concepts:
 * - Inheritance: extends HierarchicalModel<GravityOrbProjectileEntity>
 * - Polymorphism: @Override setupAnim(), renderToBuffer(), root()
 */
public class GravityOrbModel extends HierarchicalModel<GravityOrbProjectileEntity> {

    private final ModelPart modelRoot;

    public GravityOrbModel(ModelPart modelRoot) {
        this.modelRoot = modelRoot;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition pivot = partdefinition.addOrReplaceChild("pivot", CubeListBuilder.create(), PartPose.offset(2.0F, 27.0F, -2.0F));

        PartDefinition orbs = pivot.addOrReplaceChild("Orbs", CubeListBuilder.create(), PartPose.offset(-2.0F, -3.0F, 2.0F));

        orbs.addOrReplaceChild("Orb_1", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        orbs.addOrReplaceChild("Orb_2", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        orbs.addOrReplaceChild("Orb_3", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition rings = pivot.addOrReplaceChild("Rings", CubeListBuilder.create(), PartPose.offset(-2.0F, -3.0F, 2.0F));

        rings.addOrReplaceChild("Ring_1", CubeListBuilder.create().texOffs(36, 60).addBox(-6.0F, -1.0F, 6.0F, 12.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(36, 60).addBox(-6.0F, -1.0F, -8.0F, 12.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(28, 46).addBox(-8.0F, -1.0F, -8.0F, 2.0F, 2.0F, 16.0F, new CubeDeformation(0.0F))
                .texOffs(28, 46).addBox(6.0F, -1.0F, -8.0F, 2.0F, 2.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        rings.addOrReplaceChild("Ring_2", CubeListBuilder.create().texOffs(36, 60).addBox(-6.0F, -1.0F, 6.0F, 12.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(36, 60).addBox(-6.0F, -1.0F, -8.0F, 12.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(28, 46).addBox(-8.0F, -1.0F, -8.0F, 2.0F, 2.0F, 16.0F, new CubeDeformation(0.0F))
                .texOffs(28, 46).addBox(6.0F, -1.0F, -8.0F, 2.0F, 2.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override
    public void setupAnim(GravityOrbProjectileEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);
        this.animate(entity.spinAnimationState, ModAnimationDefinitions.GRAVITY_ORB_SPIN, ageInTicks, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.modelRoot.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public ModelPart root() {
        return this.modelRoot;
    }
}

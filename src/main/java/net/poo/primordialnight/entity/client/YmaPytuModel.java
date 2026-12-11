package net.poo.primordialnight.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.poo.primordialnight.entity.enums.BossPhase;
import org.joml.Vector3f;
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;

/**
 * Modelo 3D do Ymã-Pytũ (Golem Titânico do Vazio), exportado do Blockbench pelo Dev 3
 * (blockbench/yma_pytu.bbmodel, textura 256x256).
 *
 * Hierarquia de ossos:
 * root > Torso > Upper_Torso > (Head, Left_Connector > Left_Arm, Right_Connector > Right_Arm)
 * root > Right_leg, Left_Leg
 *
 * Responsible: Dev 3 (3D Modeling in Blockbench, Texture Painting & Animations)
 * OOP Concepts:
 * - Inheritance: extends HierarchicalModel<YmaPytuBossEntity>
 * - Polymorphism: @Override setupAnim(), renderToBuffer(), root()
 *
 * Reference Repository: Forge-Tutorial-1.20.X-29-attackAnimation (RhinoModel.java)
 */
public class YmaPytuModel<T extends YmaPytuBossEntity> extends HierarchicalModel<T> {

    private static final float MAX_HEAD_YAW = 30.0F;
    private static final float MAX_HEAD_PITCH = 25.0F;

    // Parte "invisível" que contém o osso "root": as animações procuram os ossos pelo nome a partir dela
    private final ModelPart modelRoot;
    private final ModelPart head;
    // Vetor reaproveitado a cada keyframe (evita criar objetos 60 vezes por segundo)
    private final Vector3f animationVectorCache = new Vector3f();

    public YmaPytuModel(ModelPart modelRoot) {
        this.modelRoot = modelRoot;
        this.head = modelRoot.getChild("root").getChild("Torso").getChild("Upper_Torso").getChild("Head");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition root = partdefinition.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

        PartDefinition torso = root.addOrReplaceChild("Torso", CubeListBuilder.create().texOffs(0, 38).addBox(-19.0F, -10.0F, -7.0F, 19.0F, 10.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offset(9.5F, -23.0F, 0.0F));

        PartDefinition upperTorso = torso.addOrReplaceChild("Upper_Torso", CubeListBuilder.create().texOffs(0, 0).addBox(-15.0F, -21.0F, -16.0F, 29.0F, 21.0F, 17.0F, new CubeDeformation(0.0F)), PartPose.offset(-9.0F, -10.0F, 6.0F));

        PartDefinition leftConnector = upperTorso.addOrReplaceChild("Left_Connector", CubeListBuilder.create().texOffs(64, 38).addBox(0.0F, -1.5F, -1.5F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(14.0F, -18.5F, -7.5F));

        leftConnector.addOrReplaceChild("Left_Arm", CubeListBuilder.create().texOffs(0, 87).addBox(0.0F, -2.5F, -4.5F, 9.0F, 33.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(4.0F, 0.0F, 0.0F));

        PartDefinition rightConnector = upperTorso.addOrReplaceChild("Right_Connector", CubeListBuilder.create().texOffs(64, 44).addBox(-4.0F, -1.5F, -1.5F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-15.0F, -18.5F, -7.5F));

        rightConnector.addOrReplaceChild("Right_Arm", CubeListBuilder.create().texOffs(52, 61).addBox(-9.0F, -2.5F, -6.0F, 9.0F, 33.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, 0.0F, 1.5F));

        upperTorso.addOrReplaceChild("Head", CubeListBuilder.create().texOffs(0, 61).addBox(-6.5F, -13.0F, -10.0F, 13.0F, 13.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offset(-0.5F, -21.0F, -3.0F));

        root.addOrReplaceChild("Right_leg", CubeListBuilder.create().texOffs(88, 38).addBox(-7.0F, -0.5F, -5.0F, 9.0F, 23.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(-7.5F, -22.5F, 0.0F));

        root.addOrReplaceChild("Left_Leg", CubeListBuilder.create().texOffs(88, 70).addBox(-2.0F, 0.0F, -4.6F, 9.0F, 23.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(7.5F, -23.0F, -0.4F));

        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);

        // A cabeça acompanha o olhar do boss (antes das animações, que somam por cima)
        this.applyHeadRotation(netHeadYaw, headPitch);

        // Caminhada: a intensidade segue a velocidade do boss (limbSwingAmount)
        this.animateWalk(ModAnimationDefinitions.YMA_PYTU_WALK_V2, limbSwing, limbSwingAmount, 2.0F, 2.5F);

        // Pesos das transições suaves (ver YmaPytuBossEntity.getCombatAnimationWeight)
        float combatWeight = entity.getCombatAnimationWeight(ageInTicks);
        float idleWeight = 1.0F - combatWeight;

        // Fase 2 tem um IDLE próprio: flutua torto e "pula quadros"
        AnimationDefinition idle = entity.getBossPhase() == BossPhase.ENRAGED
                ? ModAnimationDefinitions.YMA_PYTU_IDLE_F2
                : ModAnimationDefinitions.YMA_PYTU_IDLE_V2;
        this.animateWeighted(entity.idleAnimationState, idle, ageInTicks, idleWeight);

        // Cada AnimationState é disparado pela entidade (handleEntityEvent) quando o servidor avisa
        this.animateWeighted(entity.attackAnimationState, ModAnimationDefinitions.YMA_PYTU_ATTACK_V2, ageInTicks, combatWeight);
        this.animateWeighted(entity.attackHeldAnimationState, ModAnimationDefinitions.YMA_PYTU_ATTACK_HELD, ageInTicks, combatWeight);
        this.animateWeighted(entity.slamAnimationState, ModAnimationDefinitions.YMA_PYTU_SLAM_V2, ageInTicks, combatWeight);
        this.animateWeighted(entity.castAnimationState, ModAnimationDefinitions.YMA_PYTU_CAST_V2, ageInTicks, combatWeight);
        this.animateWeighted(entity.teleportAnimationState, ModAnimationDefinitions.YMA_PYTU_TELEPORT_V2, ageInTicks, combatWeight);
        this.animateWeighted(entity.enrageAnimationState, ModAnimationDefinitions.YMA_PYTU_ENRAGE_V2, ageInTicks, combatWeight);
        this.animateWeighted(entity.deathAnimationState, ModAnimationDefinitions.YMA_PYTU_DEATH_V2, ageInTicks, 1.0F);
    }

    /**
     * Igual ao animate() do HierarchicalModel, mas com um peso de 0 a 1 que multiplica os keyframes.
     * É o que permite misturar o IDLE com um ataque sem a pose "pular".
     */
    private void animateWeighted(AnimationState state, AnimationDefinition definition, float ageInTicks, float weight) {
        state.updateTime(ageInTicks, 1.0F);
        if (weight <= 0.0F) {
            return;
        }
        state.ifStarted(started -> KeyframeAnimations.animate(this, definition, started.getAccumulatedTime(), weight, this.animationVectorCache));
    }

    private void applyHeadRotation(float netHeadYaw, float headPitch) {
        netHeadYaw = Mth.clamp(netHeadYaw, -MAX_HEAD_YAW, MAX_HEAD_YAW);
        headPitch = Mth.clamp(headPitch, -MAX_HEAD_PITCH, MAX_HEAD_PITCH);
        this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        this.head.xRot = headPitch * Mth.DEG_TO_RAD;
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

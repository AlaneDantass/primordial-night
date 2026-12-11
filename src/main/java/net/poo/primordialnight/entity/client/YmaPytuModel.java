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
import net.poo.primordialnight.entity.custom.YmaPytuBossEntity;
import net.poo.primordialnight.entity.enums.BossPhase;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Modelo 3D do Ymã-Pytũ, versão 2 do visual ("A Noite Encerrada").
 *
 * Os 10 ossos do modelo do Dev 3 (blockbench/yma_pytu.bbmodel) continuam com os mesmos nomes e pivôs,
 * então todas as animações de ModAnimationDefinitions funcionam igual. O que mudou é o que fica
 * pendurado em cada osso: máscara alta escalonada, coroa de monólitos nas costas, massa de pedra no
 * ombro direito, vazio no peito preso pelo selo, braços e pernas em segmentos, dedos longos.
 * Na fase 2 essas peças se afastam do corpo ("ele perde a forma"), controladas por getTransformProgress().
 *
 * Hierarquia de ossos:
 * root > Torso > Upper_Torso > (Head > mask, Left_Connector > Left_Arm, Right_Connector > Right_Arm)
 * root > Right_leg, Left_Leg
 *
 * As peças (yp_00 ... yp_87) e a textura yma_pytu_v2.png foram geradas a partir do visualizador
 * aprovado (docs/yma-pytu-visualizer). Textura: 256x256 unidades, imagem 512x512 (2 px por unidade).
 *
 * Responsible: Dev 3 (modelo e animações originais); redesign visual v2
 * OOP Concepts:
 * - Inheritance: extends HierarchicalModel<YmaPytuBossEntity>
 * - Polymorphism: @Override setupAnim(), renderToBuffer(), root()
 * - Encapsulamento: PieceMotion é um record imutável com os parâmetros de cada peça
 * - Coleções: List<PieceMotion> e ArrayList de partes resolvidas
 *
 * Reference Repository: Forge-Tutorial-1.20.X-29-attackAnimation (RhinoModel.java)
 */
public class YmaPytuModel<T extends YmaPytuBossEntity> extends HierarchicalModel<T> {

    private static final float MAX_HEAD_YAW = 30.0F;
    private static final float MAX_HEAD_PITCH = 25.0F;

    /**
     * Como uma peça se move entre a fase 1 (k = 0) e a fase 2 (k = 1). Valores já no espaço do Java
     * (x e y invertidos em relação ao Blockbench). phase: 0 = sempre, 1 = só fase 1, 2 = só fase 2.
     * stream = {velocidade, comprimento} (pedaços das pernas caindo); orbit = {ângulo, raio} (lascas do peito).
     */
    private record PieceMotion(String name, int phase, boolean late, float[] p0, float[] d1, float[] d2,
                               float[] r1, float[] r2, float[] s1, float[] s2, float wob, float wob2,
                               float spin, float seed, float[] stream, float[] orbit) {
    }

    private static final List<PieceMotion> PIECES = List.of(
        new PieceMotion("yp_00", 0, false, new float[]{-9.5F, -5.0F, -0.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 17.0F, null, null),
        new PieceMotion("yp_02", 0, false, new float[]{-0.5F, -10.5F, -7.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 34.0F, null, null),
        new PieceMotion("yp_03", 0, false, new float[]{2.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{2.5F, -1.5F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, -0.4F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 41.0F, null, null),
        new PieceMotion("yp_04", 0, false, new float[]{4.5F, 1.5F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, -1.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 42.0F, null, null),
        new PieceMotion("yp_05", 0, false, new float[]{4.5F, 9.5F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{2.2F, 3.2F, 2.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.1F, -0.1F, -0.12F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.5F, 0.0F, 43.0F, null, null),
        new PieceMotion("yp_06", 0, false, new float[]{4.5F, 18.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{4.4F, 6.4F, -1.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.2F, -0.2F, -0.24F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 1.0F, 0.0F, 44.0F, null, null),
        new PieceMotion("yp_07", 0, false, new float[]{4.5F, 26.5F, 0.0F}, new float[]{0.0F, 1.8F, 0.0F}, new float[]{6.6F, 9.6F, 2.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.3F, -0.3F, -0.36F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.35F, 1.5F, 0.0F, 45.0F, null, null),
        new PieceMotion("yp_09", 0, false, new float[]{1.5F, 30.5F, -2.9F}, new float[]{0.0F, 1.8F, 0.0F}, new float[]{6.6F, 9.6F, 2.0F}, new float[]{0.05F, 0.0F, 0.0F}, new float[]{-0.3F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 52.0F, null, null),
        new PieceMotion("yp_10", 0, false, new float[]{4.5F, 30.5F, -2.4F}, new float[]{0.0F, 1.8F, 0.0F}, new float[]{6.6F, 9.6F, 2.0F}, new float[]{0.05F, 0.0F, 0.0F}, new float[]{-0.3F, 0.0F, -0.2F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 53.0F, null, null),
        new PieceMotion("yp_11", 0, false, new float[]{7.5F, 30.5F, -1.8F}, new float[]{0.0F, 1.8F, 0.0F}, new float[]{6.6F, 9.6F, 2.0F}, new float[]{0.05F, 0.0F, 0.0F}, new float[]{-0.3F, 0.0F, -0.4F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 54.0F, null, null),
        new PieceMotion("yp_12", 0, false, new float[]{-2.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-2.5F, -1.5F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.4F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 61.0F, null, null),
        new PieceMotion("yp_13", 0, false, new float[]{-4.5F, 1.5F, -1.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 62.0F, null, null),
        new PieceMotion("yp_14", 0, false, new float[]{-4.5F, 9.5F, -1.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-1.3F, 1.6F, 0.6F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.05F, 0.0F, 0.06F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 63.0F, null, null),
        new PieceMotion("yp_15", 0, false, new float[]{-4.5F, 18.0F, -1.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-2.6F, 3.2F, 1.2F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.1F, 0.0F, 0.12F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 64.0F, null, null),
        new PieceMotion("yp_16", 0, false, new float[]{-4.5F, 22.5F, -1.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-3.9F, 4.8F, 1.8F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.15F, 0.0F, 0.18F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 2.3F, 1.0F}, 0.0F, 0.0F, 0.0F, 65.0F, null, null),
        new PieceMotion("yp_18", 0, false, new float[]{-1.5F, 30.5F, -4.4F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-3.9F, 14.6F, 1.8F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.5F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 72.0F, null, null),
        new PieceMotion("yp_19", 0, false, new float[]{-4.5F, 30.5F, -3.9F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-3.9F, 14.6F, 1.8F}, new float[]{-0.08F, 0.0F, 0.0F}, new float[]{-0.5F, 0.0F, 0.2F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 73.0F, null, null),
        new PieceMotion("yp_20", 0, false, new float[]{-7.5F, 30.5F, -3.3F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-3.9F, 14.6F, 1.8F}, new float[]{-0.16F, 0.0F, 0.0F}, new float[]{-0.5F, 0.0F, 0.4F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 74.0F, null, null),
        new PieceMotion("yp_22", 0, false, new float[]{-2.5F, 2.5F, -0.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 81.0F, null, null),
        new PieceMotion("yp_23", 0, false, new float[]{-2.5F, 8.5F, -0.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.7F, 2.6F, 2.6F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.16F, 0.0F, 0.07F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{0.88F, 0.9F, 0.88F}, 0.0F, 0.4F, 0.0F, 88.0F, null, null),
        new PieceMotion("yp_24", 0, false, new float[]{-2.5F, 14.5F, -0.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-1.4F, 5.2F, 5.2F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.32F, 0.0F, 0.14F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{0.76F, 0.8F, 0.76F}, 0.0F, 0.8F, 0.0F, 95.0F, null, null),
        new PieceMotion("yp_25", 0, false, new float[]{-2.5F, 20.0F, -0.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-2.1F, 7.8F, 7.8F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.48F, 0.0F, 0.21F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{0.64F, 0.7F, 0.64F}, 0.0F, 1.2F, 0.0F, 102.0F, null, null),
        new PieceMotion("yp_27", 2, false, new float[]{0.5F, 24.0F, -3.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 109.0F, new float[]{0.35F, 10.0F}, null),
        new PieceMotion("yp_28", 2, false, new float[]{-1.85F, 23.65F, 1.85F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 116.0F, new float[]{0.42F, 12.0F}, null),
        new PieceMotion("yp_29", 2, false, new float[]{-4.2F, 23.3F, 1.2F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 123.0F, new float[]{0.49F, 14.0F}, null),
        new PieceMotion("yp_30", 2, false, new float[]{-5.5F, 24.0F, -0.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 130.0F, new float[]{0.56F, 16.0F}, null),
        new PieceMotion("yp_31", 2, false, new float[]{-0.85F, 23.65F, -1.15F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 137.0F, new float[]{0.63F, 18.0F}, null),
        new PieceMotion("yp_32", 2, false, new float[]{-3.2F, 23.3F, -1.8F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 144.0F, new float[]{0.7F, 20.0F}, null),
        new PieceMotion("yp_33", 0, false, new float[]{2.5F, 3.0F, -0.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 151.0F, null, null),
        new PieceMotion("yp_34", 0, false, new float[]{2.5F, 9.0F, -0.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.7F, 2.6F, 2.6F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.16F, 0.0F, -0.07F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{0.88F, 0.9F, 0.88F}, 0.0F, 0.4F, 0.0F, 158.0F, null, null),
        new PieceMotion("yp_35", 0, false, new float[]{2.5F, 15.0F, -0.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.4F, 5.2F, 5.2F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.32F, 0.0F, -0.14F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{0.76F, 0.8F, 0.76F}, 0.0F, 0.8F, 0.0F, 165.0F, null, null),
        new PieceMotion("yp_36", 0, false, new float[]{2.5F, 20.5F, -0.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{2.1F, 7.8F, 7.8F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.48F, 0.0F, -0.21F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{0.64F, 0.7F, 0.64F}, 0.0F, 1.2F, 0.0F, 172.0F, null, null),
        new PieceMotion("yp_38", 2, false, new float[]{5.5F, 24.5F, -3.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 179.0F, new float[]{0.35F, 10.0F}, null),
        new PieceMotion("yp_39", 2, false, new float[]{3.15F, 24.15F, 2.25F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 186.0F, new float[]{0.42F, 12.0F}, null),
        new PieceMotion("yp_40", 2, false, new float[]{0.8F, 23.8F, 1.6F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 193.0F, new float[]{0.49F, 14.0F}, null),
        new PieceMotion("yp_41", 2, false, new float[]{-0.5F, 24.5F, -0.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 200.0F, new float[]{0.56F, 16.0F}, null),
        new PieceMotion("yp_42", 2, false, new float[]{4.15F, 24.15F, -0.75F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 207.0F, new float[]{0.63F, 18.0F}, null),
        new PieceMotion("yp_43", 2, false, new float[]{1.8F, 23.8F, -1.4F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 214.0F, new float[]{0.7F, 20.0F}, null),
        new PieceMotion("yp_44", 0, false, new float[]{6.3F, 6.5F, -1.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{5.0F, 2.0F, 2.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.4F, -0.6F, 0.3F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.8F, 0.0F, 221.0F, null, null),
        new PieceMotion("yp_45", 0, false, new float[]{-12.5F, -21.0F, -9.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-6.0F, -10.0F, 2.0F}, new float[]{0.0F, 0.0F, -0.12F}, new float[]{-0.3F, -0.5F, -0.6F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.8F, 0.15F, 228.0F, null, null),
        new PieceMotion("yp_46", 0, false, new float[]{-13.0F, -28.0F, -9.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-9.0F, -16.0F, 1.0F}, new float[]{0.0F, 0.0F, -0.25F}, new float[]{-0.5F, -0.2F, -0.9F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 1.0F, 0.2F, 229.0F, null, null),
        new PieceMotion("yp_47", 0, false, new float[]{-7.5F, -23.0F, -6.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-3.0F, -7.0F, -3.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-0.4F, -0.4F, 0.2F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.6F, 0.0F, 230.0F, null, null),
        new PieceMotion("yp_48", 0, false, new float[]{10.5F, -25.5F, -8.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{8.0F, -10.0F, 0.0F}, new float[]{0.0F, -0.08F, 0.06F}, new float[]{-0.3F, -0.6F, 0.5F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.5F, 1.2F, 0.1F, 231.0F, null, null),
        new PieceMotion("yp_49", 0, false, new float[]{-10.5F, -17.0F, -2.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-7.0F, -16.0F, 7.0F}, new float[]{-0.12F, 0.0F, -0.22F}, new float[]{-0.3F, -0.2F, -0.55F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 1.2F, 0.05F, 238.0F, null, null),
        new PieceMotion("yp_50", 0, false, new float[]{-3.0F, -19.0F, -1.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{-1.0F, -24.0F, 9.0F}, new float[]{-0.16F, 0.0F, -0.06F}, new float[]{-0.45F, 0.0F, -0.12F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 1.2F, 0.05F, 245.0F, null, null),
        new PieceMotion("yp_51", 0, false, new float[]{3.75F, -19.0F, -2.25F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{3.0F, -19.0F, 8.0F}, new float[]{-0.08F, 0.0F, 0.14F}, new float[]{-0.22F, 0.0F, 0.38F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 1.2F, 0.05F, 252.0F, null, null),
        new PieceMotion("yp_52", 0, false, new float[]{11.0F, -17.0F, -3.25F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{8.0F, -12.0F, 6.0F}, new float[]{-0.12F, 0.0F, 0.34F}, new float[]{-0.3F, 0.0F, 0.75F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 1.2F, 0.05F, 259.0F, null, null),
        new PieceMotion("yp_53", 0, false, new float[]{-0.5F, -57.0F, -1.75F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, -28.0F, 12.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, -0.8F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 1.0F, 1.2F, 0.05F, 266.0F, null, null),
        new PieceMotion("yp_54", 0, false, new float[]{-3.25F, 0.0F, 0.3F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 267.0F, null, null),
        new PieceMotion("yp_55", 0, false, new float[]{3.25F, 0.0F, 0.3F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 268.0F, null, null),
        new PieceMotion("yp_56", 0, false, new float[]{-2.25F, -12.0F, 0.9F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 269.0F, null, null),
        new PieceMotion("yp_57", 0, false, new float[]{2.25F, -12.0F, 0.9F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 270.0F, null, null),
        new PieceMotion("yp_58", 0, false, new float[]{-1.0F, -17.5F, 1.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 271.0F, null, null),
        new PieceMotion("yp_59", 0, false, new float[]{1.0F, -17.5F, 1.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 272.0F, null, null),
        new PieceMotion("yp_60", 0, false, new float[]{-3.5F, -3.1F, -0.85F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.22F}, new float[]{0.0F, 0.0F, 0.22F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 273.0F, null, null),
        new PieceMotion("yp_61", 0, false, new float[]{3.5F, -3.1F, -0.85F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, -0.22F}, new float[]{0.0F, 0.0F, -0.22F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 274.0F, null, null),
        new PieceMotion("yp_62", 0, false, new float[]{6.65F, 4.75F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 275.0F, null, null),
        new PieceMotion("yp_63", 0, false, new float[]{-6.55F, 1.65F, 0.1F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 276.0F, null, null),
        new PieceMotion("yp_64", 0, false, new float[]{-2.7F, 0.725F, -0.47F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.36F}, new float[]{0.0F, 0.0F, 0.36F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 277.0F, null, null),
        new PieceMotion("yp_65", 0, false, new float[]{2.8F, 0.925F, -0.47F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, -0.36F}, new float[]{0.0F, 0.0F, -0.36F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 278.0F, null, null),
        new PieceMotion("yp_66", 0, true, new float[]{0.0F, -8.25F, -0.5F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{2.2F, 1.05F, 1.0F}, 0.0F, 0.0F, 0.0F, 279.0F, null, null),
        new PieceMotion("yp_74", 0, false, new float[]{-6.4231F, -12.8322F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 286.0F, null, new float[]{0.3F, 6.2F}),
        new PieceMotion("yp_75", 0, false, new float[]{-4.8741F, -16.8444F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 287.0F, null, new float[]{0.9283F, 7.3F}),
        new PieceMotion("yp_76", 0, false, new float[]{-0.6192F, -19.3992F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 288.0F, null, new float[]{1.5566F, 8.4F}),
        new PieceMotion("yp_77", 0, false, new float[]{3.0726F, -16.0672F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 289.0F, null, new float[]{2.1849F, 6.2F}),
        new PieceMotion("yp_78", 0, false, new float[]{6.4099F, -13.3544F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 290.0F, null, new float[]{2.8132F, 7.3F}),
        new PieceMotion("yp_79", 0, false, new float[]{7.5251F, -8.5184F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 291.0F, null, new float[]{3.4415F, 8.4F}),
        new PieceMotion("yp_80", 0, false, new float[]{3.2155F, -6.0366F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 292.0F, null, new float[]{4.0698F, 6.2F}),
        new PieceMotion("yp_81", 0, false, new float[]{-0.3957F, -3.7007F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 293.0F, null, new float[]{4.6981F, 7.3F}),
        new PieceMotion("yp_82", 0, false, new float[]{-5.3397F, -4.1343F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 294.0F, null, new float[]{5.3264F, 8.4F}),
        new PieceMotion("yp_83", 0, false, new float[]{-6.3685F, -8.9998F, -16.475F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 1.0F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.0F, 0.0F, 0.0F, 295.0F, null, new float[]{5.9547F, 6.2F}),
        new PieceMotion("yp_86", 2, false, new float[]{-9.5F, -10.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{0.0F, 0.0F, 0.0F}, new float[]{1.0F, 0.01F, 1.0F}, new float[]{1.0F, 2.2F, 1.0F}, 0.0F, 0.0F, 0.0F, 296.0F, null, null)
    );

    private static final String[] RING_NAMES = {"yp_01", "yp_08", "yp_17", "yp_26", "yp_37"};
    private static final String[] EYE_NAMES = {"yp_67", "yp_68", "yp_69", "yp_70", "yp_71", "yp_72", "yp_73"};
    private static final float[] EYE_THRESHOLDS = {0F, 0.1429F, 0.2857F, 0.4286F, 0.5714F, 0.7143F, 0.8571F};

    // Parte "invisível" que contém o osso "root": as animações procuram os ossos pelo nome a partir dela
    private final ModelPart modelRoot;
    private final ModelPart rootBone;
    private final ModelPart upperTorso;
    private final ModelPart head;
    private final ModelPart mask;
    private final ModelPart maskLeft;
    private final ModelPart maskRight;
    private final ModelPart seal;
    private final ModelPart brokenSeal;
    private final ModelPart core;
    private final List<ModelPart> pieceParts = new ArrayList<>();
    private final List<ModelPart> rings = new ArrayList<>();
    private final List<ModelPart> eyes = new ArrayList<>();
    // Vetor reaproveitado a cada keyframe (evita criar objetos 60 vezes por segundo)
    private final Vector3f animationVectorCache = new Vector3f();
    // Progresso da transformação no último quadro (a camada de brilho usa para escolher a textura)
    private float lastTransformProgress = 0.0F;

    public YmaPytuModel(ModelPart modelRoot) {
        this.modelRoot = modelRoot;
        this.rootBone = modelRoot.getChild("root");
        this.upperTorso = this.rootBone.getChild("Torso").getChild("Upper_Torso");
        this.head = this.upperTorso.getChild("Head");
        this.mask = this.head.getChild("mask");
        this.maskLeft = this.mask.getChild("mask_left");
        this.maskRight = this.mask.getChild("mask_right");
        this.seal = this.part("yp_84");
        this.brokenSeal = this.part("yp_85");
        this.core = this.part("yp_87");
        for (PieceMotion piece : PIECES) {
            this.pieceParts.add(this.part(piece.name()));
        }
        for (String name : RING_NAMES) {
            this.rings.add(this.part(name));
        }
        for (String name : EYE_NAMES) {
            this.eyes.add(this.part(name));
        }
    }

    private ModelPart part(String name) {
        return this.getAnyDescendantWithName(name)
                .orElseThrow(() -> new IllegalStateException("Peça do modelo não encontrada: " + name));
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition parts = meshdefinition.getRoot();

        // Ossos do Dev 3 (mesmos nomes e pivôs); os cubos agora são peças filhas
        PartDefinition BONE_root = parts.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition BONE_Torso = BONE_root.addOrReplaceChild("Torso", CubeListBuilder.create(), PartPose.offset(9.5F, -23.0F, 0.0F));
        PartDefinition BONE_Upper_Torso = BONE_Torso.addOrReplaceChild("Upper_Torso", CubeListBuilder.create(), PartPose.offset(-9.0F, -10.0F, 6.0F));
        PartDefinition BONE_Left_Connector = BONE_Upper_Torso.addOrReplaceChild("Left_Connector", CubeListBuilder.create(), PartPose.offset(14.0F, -18.5F, -7.5F));
        PartDefinition BONE_Left_Arm = BONE_Left_Connector.addOrReplaceChild("Left_Arm", CubeListBuilder.create(), PartPose.offset(4.0F, 0.0F, 0.0F));
        PartDefinition BONE_Right_Connector = BONE_Upper_Torso.addOrReplaceChild("Right_Connector", CubeListBuilder.create(), PartPose.offset(-15.0F, -18.5F, -7.5F));
        PartDefinition BONE_Right_Arm = BONE_Right_Connector.addOrReplaceChild("Right_Arm", CubeListBuilder.create(), PartPose.offset(-4.0F, 0.0F, 1.5F));
        PartDefinition BONE_Head = BONE_Upper_Torso.addOrReplaceChild("Head", CubeListBuilder.create(), PartPose.offset(-0.5F, -21.0F, -3.0F));
        PartDefinition BONE_Right_leg = BONE_root.addOrReplaceChild("Right_leg", CubeListBuilder.create(), PartPose.offset(-7.5F, -22.5F, 0.0F));
        PartDefinition BONE_Left_Leg = BONE_root.addOrReplaceChild("Left_Leg", CubeListBuilder.create(), PartPose.offset(7.5F, -23.0F, -0.4F));
        PartDefinition mask = BONE_Head.addOrReplaceChild("mask", CubeListBuilder.create(), PartPose.offset(0.0F, -5.0F, -11.0F));
        PartDefinition maskLeft = mask.addOrReplaceChild("mask_left", CubeListBuilder.create(), PartPose.ZERO);
        PartDefinition maskRight = mask.addOrReplaceChild("mask_right", CubeListBuilder.create(), PartPose.ZERO);

        // Peças do visual v2
        BONE_Torso.addOrReplaceChild("yp_00", CubeListBuilder.create().texOffs(0, 40).addBox(-9.5F, -5.0F, -6.5F, 19.0F, 10.0F, 13.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-9.5F, -5.0F, -0.5F, 0.0F, 0.0F, 0.0F));
        BONE_Torso.addOrReplaceChild("yp_01", CubeListBuilder.create().texOffs(54, 81).addBox(-19.2F, -7.0F, -7.2F, 19.4F, 1.0F, 13.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_02", CubeListBuilder.create().texOffs(16, 0).addBox(-14.5F, -10.5F, -8.5F, 29.0F, 21.0F, 17.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-0.5F, -10.5F, -7.5F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Connector.addOrReplaceChild("yp_03", CubeListBuilder.create().texOffs(154, 125).addBox(-2.0F, -1.5F, -1.5F, 4.0F, 3.0F, 3.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_04", CubeListBuilder.create().texOffs(45, 63).addBox(-4.5F, -4.0F, -4.5F, 9.0F, 8.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(4.5F, 1.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_05", CubeListBuilder.create().texOffs(81, 63).addBox(-4.5F, -4.0F, -4.5F, 9.0F, 8.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(4.5F, 9.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_06", CubeListBuilder.create().texOffs(214, 40).addBox(-4.5F, -4.5F, -4.5F, 9.0F, 9.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(4.5F, 18.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_07", CubeListBuilder.create().texOffs(117, 63).addBox(-4.5F, -4.0F, -4.5F, 9.0F, 8.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(4.5F, 28.3F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_08", CubeListBuilder.create().texOffs(94, 113).addBox(-0.25F, 5.3F, -4.75F, 9.5F, 1.2F, 9.5F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_09", CubeListBuilder.create().texOffs(132, 113).addBox(-1.0F, 0.0F, -1.1F, 2.0F, 8.0F, 2.2F, CubeDeformation.NONE), PartPose.offsetAndRotation(1.5F, 32.3F, -2.9F, 0.05F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_10", CubeListBuilder.create().texOffs(208, 98).addBox(-1.0F, 0.0F, -1.1F, 2.0F, 10.0F, 2.2F, CubeDeformation.NONE), PartPose.offsetAndRotation(4.5F, 32.3F, -2.4F, 0.05F, 0.0F, 0.0F));
        BONE_Left_Arm.addOrReplaceChild("yp_11", CubeListBuilder.create().texOffs(141, 113).addBox(-1.0F, 0.0F, -1.1F, 2.0F, 8.0F, 2.2F, CubeDeformation.NONE), PartPose.offsetAndRotation(7.5F, 32.3F, -1.8F, 0.05F, 0.0F, 0.0F));
        BONE_Right_Connector.addOrReplaceChild("yp_12", CubeListBuilder.create().texOffs(168, 125).addBox(-2.0F, -1.5F, -1.5F, 4.0F, 3.0F, 3.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_13", CubeListBuilder.create().texOffs(153, 63).addBox(-4.5F, -4.0F, -4.5F, 9.0F, 8.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-4.5F, 1.5F, -1.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_14", CubeListBuilder.create().texOffs(189, 63).addBox(-4.5F, -4.0F, -4.5F, 9.0F, 8.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-4.5F, 9.5F, -1.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_15", CubeListBuilder.create().texOffs(0, 63).addBox(-4.5F, -4.5F, -4.5F, 9.0F, 9.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-4.5F, 18.0F, -1.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_16", CubeListBuilder.create().texOffs(0, 81).addBox(-4.5F, 0.0F, -4.5F, 9.0F, 8.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-4.5F, 22.5F, -1.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_17", CubeListBuilder.create().texOffs(150, 113).addBox(-9.25F, 5.3F, -6.25F, 9.5F, 1.2F, 9.5F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_18", CubeListBuilder.create().texOffs(36, 81).addBox(-1.0F, 0.0F, -1.1F, 2.0F, 13.0F, 2.2F, CubeDeformation.NONE), PartPose.offsetAndRotation(-1.5F, 30.5F, -4.4F, 0.0F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_19", CubeListBuilder.create().texOffs(36, 63).addBox(-1.0F, 0.0F, -1.1F, 2.0F, 15.0F, 2.2F, CubeDeformation.NONE), PartPose.offsetAndRotation(-4.5F, 30.5F, -3.9F, -0.08F, 0.0F, 0.0F));
        BONE_Right_Arm.addOrReplaceChild("yp_20", CubeListBuilder.create().texOffs(45, 81).addBox(-1.0F, 0.0F, -1.1F, 2.0F, 13.0F, 2.2F, CubeDeformation.NONE), PartPose.offsetAndRotation(-7.5F, 30.5F, -3.3F, -0.16F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_21", CubeListBuilder.create().texOffs(134, 0).addBox(-6.5F, -13.0F, -10.0F, 13.0F, 13.0F, 13.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_22", CubeListBuilder.create().texOffs(120, 81).addBox(-4.5F, -3.0F, -4.5F, 9.0F, 6.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-2.5F, 2.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_23", CubeListBuilder.create().texOffs(156, 81).addBox(-4.5F, -3.0F, -4.5F, 9.0F, 6.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-2.5F, 8.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_24", CubeListBuilder.create().texOffs(192, 81).addBox(-4.5F, -3.0F, -4.5F, 9.0F, 6.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-2.5F, 14.5F, -0.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_25", CubeListBuilder.create().texOffs(136, 98).addBox(-4.5F, -2.5F, -4.5F, 9.0F, 5.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-2.5F, 20.0F, -0.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_26", CubeListBuilder.create().texOffs(188, 113).addBox(-7.2F, 6.5F, -5.2F, 9.4F, 1.0F, 9.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_27", CubeListBuilder.create().texOffs(86, 136).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.5F, 24.0F, -3.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_28", CubeListBuilder.create().texOffs(222, 125).addBox(-0.85F, -0.85F, -0.85F, 1.7F, 1.7F, 1.7F, CubeDeformation.NONE), PartPose.offsetAndRotation(-1.85F, 23.65F, 1.85F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_29", CubeListBuilder.create().texOffs(182, 125).addBox(-1.2F, -1.2F, -1.2F, 2.4F, 2.4F, 2.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(-4.2F, 23.3F, 1.2F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_30", CubeListBuilder.create().texOffs(90, 136).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-5.5F, 24.0F, -0.5F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_31", CubeListBuilder.create().texOffs(229, 125).addBox(-0.85F, -0.85F, -0.85F, 1.7F, 1.7F, 1.7F, CubeDeformation.NONE), PartPose.offsetAndRotation(-0.85F, 23.65F, -1.15F, 0.0F, 0.0F, 0.0F));
        BONE_Right_leg.addOrReplaceChild("yp_32", CubeListBuilder.create().texOffs(192, 125).addBox(-1.2F, -1.2F, -1.2F, 2.4F, 2.4F, 2.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(-3.2F, 23.3F, -1.8F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_33", CubeListBuilder.create().texOffs(0, 98).addBox(-4.5F, -3.0F, -4.5F, 9.0F, 6.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(2.5F, 3.0F, -0.1F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_34", CubeListBuilder.create().texOffs(36, 98).addBox(-4.5F, -3.0F, -4.5F, 9.0F, 6.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(2.5F, 9.0F, -0.1F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_35", CubeListBuilder.create().texOffs(72, 98).addBox(-4.5F, -3.0F, -4.5F, 9.0F, 6.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(2.5F, 15.0F, -0.1F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_36", CubeListBuilder.create().texOffs(172, 98).addBox(-4.5F, -2.5F, -4.5F, 9.0F, 5.0F, 9.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(2.5F, 20.5F, -0.1F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_37", CubeListBuilder.create().texOffs(0, 125).addBox(-2.2F, 7.0F, -4.8F, 9.4F, 1.0F, 9.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_38", CubeListBuilder.create().texOffs(94, 136).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(5.5F, 24.5F, -3.1F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_39", CubeListBuilder.create().texOffs(236, 125).addBox(-0.85F, -0.85F, -0.85F, 1.7F, 1.7F, 1.7F, CubeDeformation.NONE), PartPose.offsetAndRotation(3.15F, 24.15F, 2.25F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_40", CubeListBuilder.create().texOffs(202, 125).addBox(-1.2F, -1.2F, -1.2F, 2.4F, 2.4F, 2.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.8F, 23.8F, 1.6F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_41", CubeListBuilder.create().texOffs(98, 136).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-0.5F, 24.5F, -0.1F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_42", CubeListBuilder.create().texOffs(243, 125).addBox(-0.85F, -0.85F, -0.85F, 1.7F, 1.7F, 1.7F, CubeDeformation.NONE), PartPose.offsetAndRotation(4.15F, 24.15F, -0.75F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_43", CubeListBuilder.create().texOffs(212, 125).addBox(-1.2F, -1.2F, -1.2F, 2.4F, 2.4F, 2.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(1.8F, 23.8F, -1.4F, 0.0F, 0.0F, 0.0F));
        BONE_Left_Leg.addOrReplaceChild("yp_44", CubeListBuilder.create().texOffs(217, 98).addBox(-1.8F, -3.5F, -2.5F, 3.6F, 7.0F, 5.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(6.3F, 6.5F, -1.1F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_45", CubeListBuilder.create().texOffs(108, 98).addBox(-3.0F, -7.0F, -4.0F, 6.0F, 7.0F, 8.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-12.5F, -21.0F, -9.0F, 0.0F, 0.0F, -0.12F));
        BONE_Upper_Torso.addOrReplaceChild("yp_46", CubeListBuilder.create().texOffs(38, 125).addBox(-1.5F, -6.0F, -2.0F, 3.0F, 6.0F, 4.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-13.0F, -28.0F, -9.0F, 0.0F, 0.0F, -0.25F));
        BONE_Upper_Torso.addOrReplaceChild("yp_47", CubeListBuilder.create().texOffs(63, 125).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-7.5F, -23.0F, -6.0F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_48", CubeListBuilder.create().texOffs(0, 113).addBox(-4.0F, -1.0F, -5.0F, 8.0F, 2.0F, 10.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(10.5F, -25.5F, -8.0F, 0.0F, -0.08F, 0.06F));
        BONE_Upper_Torso.addOrReplaceChild("yp_49", CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -36.0F, -2.0F, 4.0F, 36.0F, 4.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-10.5F, -17.0F, -2.0F, -0.12F, 0.0F, -0.22F));
        BONE_Upper_Torso.addOrReplaceChild("yp_50", CubeListBuilder.create().texOffs(122, 0).addBox(-1.5F, -24.0F, -1.5F, 3.0F, 24.0F, 3.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-3.0F, -19.0F, -1.5F, -0.16F, 0.0F, -0.06F));
        BONE_Upper_Torso.addOrReplaceChild("yp_51", CubeListBuilder.create().texOffs(108, 0).addBox(-1.75F, -29.0F, -1.75F, 3.5F, 29.0F, 3.5F, CubeDeformation.NONE), PartPose.offsetAndRotation(3.75F, -19.0F, -2.25F, -0.08F, 0.0F, 0.14F));
        BONE_Upper_Torso.addOrReplaceChild("yp_52", CubeListBuilder.create().texOffs(186, 0).addBox(-1.5F, -20.0F, -1.75F, 3.0F, 20.0F, 3.5F, CubeDeformation.NONE), PartPose.offsetAndRotation(11.0F, -17.0F, -3.25F, -0.12F, 0.0F, 0.34F));
        BONE_Upper_Torso.addOrReplaceChild("yp_53", CubeListBuilder.create().texOffs(52, 125).addBox(-1.5F, -7.0F, -1.25F, 3.0F, 7.0F, 2.5F, CubeDeformation.NONE), PartPose.offsetAndRotation(-0.5F, -57.0F, -1.75F, 0.0F, 0.0F, 0.0F));
        maskLeft.addOrReplaceChild("yp_54", CubeListBuilder.create().texOffs(182, 40).addBox(-3.25F, -9.0F, -0.7F, 6.5F, 18.0F, 1.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(-3.25F, 0.0F, 0.3F, 0.0F, 0.0F, 0.0F));
        maskRight.addOrReplaceChild("yp_55", CubeListBuilder.create().texOffs(198, 40).addBox(-3.25F, -9.0F, -0.7F, 6.5F, 18.0F, 1.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(3.25F, 0.0F, 0.3F, 0.0F, 0.0F, 0.0F));
        maskLeft.addOrReplaceChild("yp_56", CubeListBuilder.create().texOffs(79, 125).addBox(-2.25F, -3.0F, -0.9F, 4.5F, 6.0F, 1.8F, CubeDeformation.NONE), PartPose.offsetAndRotation(-2.25F, -12.0F, 0.9F, 0.0F, 0.0F, 0.0F));
        maskRight.addOrReplaceChild("yp_57", CubeListBuilder.create().texOffs(92, 125).addBox(-2.25F, -3.0F, -0.9F, 4.5F, 6.0F, 1.8F, CubeDeformation.NONE), PartPose.offsetAndRotation(2.25F, -12.0F, 0.9F, 0.0F, 0.0F, 0.0F));
        maskLeft.addOrReplaceChild("yp_58", CubeListBuilder.create().texOffs(131, 125).addBox(-1.0F, -2.5F, -0.7F, 2.0F, 5.0F, 1.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(-1.0F, -17.5F, 1.1F, 0.0F, 0.0F, 0.0F));
        maskRight.addOrReplaceChild("yp_59", CubeListBuilder.create().texOffs(138, 125).addBox(-1.0F, -2.5F, -0.7F, 2.0F, 5.0F, 1.4F, CubeDeformation.NONE), PartPose.offsetAndRotation(1.0F, -17.5F, 1.1F, 0.0F, 0.0F, 0.0F));
        maskLeft.addOrReplaceChild("yp_60", CubeListBuilder.create().texOffs(14, 136).addBox(-3.1F, -0.7F, -0.45F, 6.2F, 1.4F, 0.9F, CubeDeformation.NONE), PartPose.offsetAndRotation(-3.5F, -3.1F, -0.85F, 0.0F, 0.0F, 0.22F));
        maskRight.addOrReplaceChild("yp_61", CubeListBuilder.create().texOffs(29, 136).addBox(-3.1F, -0.7F, -0.45F, 6.2F, 1.4F, 0.9F, CubeDeformation.NONE), PartPose.offsetAndRotation(3.5F, -3.1F, -0.85F, 0.0F, 0.0F, -0.22F));
        maskRight.addOrReplaceChild("yp_62", CubeListBuilder.create().texOffs(145, 125).addBox(-1.05F, -2.25F, -1.0F, 2.1F, 4.5F, 2.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(6.65F, 4.75F, 0.0F, 0.0F, 0.0F, 0.0F));
        maskLeft.addOrReplaceChild("yp_63", CubeListBuilder.create().texOffs(105, 125).addBox(-0.95F, -2.85F, -0.9F, 1.9F, 5.7F, 1.8F, CubeDeformation.NONE), PartPose.offsetAndRotation(-6.55F, 1.65F, 0.1F, 0.0F, 0.0F, 0.0F));
        maskLeft.addOrReplaceChild("yp_64", CubeListBuilder.create().texOffs(106, 136).addBox(-1.7F, -0.375F, -0.09F, 3.4F, 0.75F, 0.18F, CubeDeformation.NONE), PartPose.offsetAndRotation(-2.7F, 0.725F, -0.47F, 0.0F, 0.0F, 0.36F));
        maskRight.addOrReplaceChild("yp_65", CubeListBuilder.create().texOffs(114, 136).addBox(-1.9F, -0.375F, -0.09F, 3.8F, 0.75F, 0.18F, CubeDeformation.NONE), PartPose.offsetAndRotation(2.8F, 0.925F, -0.47F, 0.0F, 0.0F, -0.36F));
        mask.addOrReplaceChild("yp_66", CubeListBuilder.create().texOffs(113, 125).addBox(-0.35F, -3.75F, -0.1F, 0.7F, 7.5F, 0.2F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, -8.25F, -0.5F, 0.0F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_67", CubeListBuilder.create().texOffs(122, 136).addBox(3.2998F, -9.4902F, -10.15F, 0.7002F, 0.4902F, 0.13F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_68", CubeListBuilder.create().texOffs(124, 136).addBox(-3.6672F, -10.947F, -10.15F, 1.0672F, 0.747F, 0.13F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_69", CubeListBuilder.create().texOffs(127, 136).addBox(-0.4148F, -7.2504F, -10.15F, 1.2148F, 0.8504F, 0.13F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_70", CubeListBuilder.create().texOffs(130, 136).addBox(-4.6843F, -5.219F, -10.15F, 0.8843F, 0.619F, 0.13F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_71", CubeListBuilder.create().texOffs(133, 136).addBox(4.2366F, -4.2743F, -10.15F, 0.9634F, 0.6743F, 0.13F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_72", CubeListBuilder.create().texOffs(136, 136).addBox(-1.8374F, -2.9862F, -10.15F, 0.8374F, 0.5862F, 0.13F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Head.addOrReplaceChild("yp_73", CubeListBuilder.create().texOffs(102, 136).addBox(1.0169F, -2.3682F, -10.15F, 1.3831F, 0.9682F, 0.13F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_74", CubeListBuilder.create().texOffs(44, 136).addBox(-0.6F, -0.6F, -0.425F, 1.2F, 1.2F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(-6.4231F, -12.8322F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_75", CubeListBuilder.create().texOffs(49, 136).addBox(-0.825F, -0.825F, -0.425F, 1.65F, 1.65F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(-4.8741F, -16.8444F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_76", CubeListBuilder.create().texOffs(54, 136).addBox(-1.05F, -1.05F, -0.425F, 2.1F, 2.1F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(-0.6192F, -19.3992F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_77", CubeListBuilder.create().texOffs(0, 136).addBox(-1.275F, -1.275F, -0.425F, 2.55F, 2.55F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(3.0726F, -16.0672F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_78", CubeListBuilder.create().texOffs(60, 136).addBox(-0.6F, -0.6F, -0.425F, 1.2F, 1.2F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(6.4099F, -13.3544F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_79", CubeListBuilder.create().texOffs(65, 136).addBox(-0.825F, -0.825F, -0.425F, 1.65F, 1.65F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(7.5251F, -8.5184F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_80", CubeListBuilder.create().texOffs(70, 136).addBox(-1.05F, -1.05F, -0.425F, 2.1F, 2.1F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(3.2155F, -6.0366F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_81", CubeListBuilder.create().texOffs(7, 136).addBox(-1.275F, -1.275F, -0.425F, 2.55F, 2.55F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(-0.3957F, -3.7007F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_82", CubeListBuilder.create().texOffs(76, 136).addBox(-0.6F, -0.6F, -0.425F, 1.2F, 1.2F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(-5.3397F, -4.1343F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_83", CubeListBuilder.create().texOffs(81, 136).addBox(-0.825F, -0.825F, -0.425F, 1.65F, 1.65F, 0.85F, CubeDeformation.NONE), PartPose.offsetAndRotation(-6.3685F, -8.9998F, -16.475F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_84", CubeListBuilder.create().texOffs(64, 40).addBox(-15.0F, -21.0F, -16.14F, 29.0F, 21.0F, 0.08F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_85", CubeListBuilder.create().texOffs(123, 40).addBox(-15.0F, -21.0F, -16.14F, 29.0F, 21.0F, 0.08F, CubeDeformation.NONE), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Torso.addOrReplaceChild("yp_86", CubeListBuilder.create().texOffs(36, 113).addBox(-9.0F, -0.8F, -6.0F, 18.0F, 0.8F, 11.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-9.5F, -10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        BONE_Upper_Torso.addOrReplaceChild("yp_87", CubeListBuilder.create().texOffs(115, 125).addBox(-4.0F, -4.0F, 0.0F, 8.0F, 8.0F, 0.0F, CubeDeformation.NONE), PartPose.offsetAndRotation(-0.5F, -11.0F, -16.8F, 0.0F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        // Volta tudo à pose inicial (escala também: a animação de teleporte achata o corpo)
        this.root().getAllParts().forEach(part -> {
            part.resetPose();
            part.xScale = 1.0F;
            part.yScale = 1.0F;
            part.zScale = 1.0F;
        });

        // A cabeça acompanha o olhar do boss (antes das animações, que somam por cima)
        this.applyHeadRotation(netHeadYaw, headPitch);

        // Caminhada: a intensidade segue a velocidade do boss (limbSwingAmount)
        this.animateWalk(ModAnimationDefinitions.YMA_PYTU_WALK_V2, limbSwing, limbSwingAmount, 2.0F, 2.5F);

        // Pesos das transições suaves (ver YmaPytuBossEntity.getCombatAnimationWeight)
        float combatWeight = entity.getCombatAnimationWeight(ageInTicks);
        float idleWeight = 1.0F - combatWeight;

        // Fase 2 tem um IDLE próprio: flutua torto e "pula quadros"
        AnimationDefinition idle = entity.getBossPhase() != BossPhase.PHASE_ONE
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

        // Visual v2: peças entre a fase 1 e a fase 2
        float transform = entity.getTransformProgress(ageInTicks);
        this.lastTransformProgress = transform;
        this.applyTransformation(transform, ageInTicks / 20.0F);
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

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static float lerp(float[] a, float[] b, int i, float t) {
        return a[i] + (b[i] - a[i]) * t;
    }

    /**
     * t = 0 é a fase 1 (contenção vencendo), t = 1 é a fase 2 (a forma se desfaz).
     * k move o corpo; k2 começa depois e cuida do que se revela (máscara, fenda, olhos).
     */
    private void applyTransformation(float t, float time) {
        float k = smooth(t);
        float k2 = smooth((t - 0.35F) / 0.65F);

        // A cabeça nunca fica reta; na fase 2 o tronco sobe e o corpo flutua
        this.head.zRot += 0.07F + 0.15F * k;
        this.upperTorso.zRot += 0.1F * k;
        this.upperTorso.xRot -= 0.06F * k;
        this.upperTorso.y -= 3.8F * k;
        this.rootBone.y -= k * (7.0F + Mth.sin(time * 1.1F) * 1.2F);

        for (int i = 0; i < PIECES.size(); i++) {
            this.applyPiece(PIECES.get(i), this.pieceParts.get(i), k, k2, time);
        }

        // A máscara se solta do rosto e se parte ao meio; atrás dela não há rosto
        this.mask.y -= 6.0F * k2;
        this.mask.z -= 7.0F * k2;
        this.mask.xRot += 0.32F * k2;
        this.mask.yRot -= 0.1F * k2;
        this.mask.zRot += 0.18F * k2 + Mth.sin(time * 0.8F) * 0.03F * k2;
        this.maskLeft.x -= 2.2F * k2;
        this.maskLeft.yRot -= 0.32F * k2;
        this.maskRight.x += 2.6F * k2;
        this.maskRight.y += 1.6F * k2;
        this.maskRight.yRot += 0.42F * k2;
        this.maskRight.zRot += 0.1F * k2;
        for (int i = 0; i < this.eyes.size(); i++) {
            this.eyes.get(i).visible = k2 > 0.25F + EYE_THRESHOLDS[i] * 0.7F;
        }

        // As cintas de contenção escorregam; o selo se parte; o vazio cresce
        for (int i = 0; i < this.rings.size(); i++) {
            ModelPart ring = this.rings.get(i);
            ring.y += 3.5F * k * (1.0F + (i % 2) * 0.4F);
            ring.zRot += (i % 2 == 1 ? -1.0F : 1.0F) * 0.3F * k;
        }
        this.seal.visible = k < 0.5F;
        this.brokenSeal.visible = k >= 0.5F;
        float coreScale = (7.0F + 9.0F * k) / 8.0F;
        this.core.xScale = coreScale;
        this.core.yScale = coreScale;
    }

    private void applyPiece(PieceMotion p, ModelPart part, float k, float k2, float time) {
        float kk = p.late() ? k2 : k;
        if (p.stream() != null) {
            // Pedaços das pernas se desfazendo em fios (só na fase 2)
            float ph = (time * p.stream()[0] + p.seed() * 0.13F) % 1.0F;
            part.visible = k > 0.05F;
            part.x = p.p0()[0];
            part.y = p.p0()[1] + ph * p.stream()[1] * k;
            part.z = p.p0()[2] + ph * 3.0F;
            float s = Math.max(0.001F, k * (1.0F - ph));
            part.xScale = s;
            part.yScale = s;
            part.zScale = s;
            return;
        }
        if (p.orbit() != null) {
            // Lascas do peito: encaixadas na fase 1, orbitando e caindo no vazio na fase 2
            float a0 = p.orbit()[0];
            float r0 = p.orbit()[1];
            float a = a0 + time * 0.45F * k;
            float r = r0 * (1.0F + 0.7F * k) * (1.0F - 0.25F * k * ((time * 0.3F + p.seed()) % 1.0F));
            part.x = p.p0()[0] - (Mth.cos(a) * r - Mth.cos(a0) * r0);
            part.y = p.p0()[1] - (Mth.sin(a) * r - Mth.sin(a0) * r0);
            part.z = p.p0()[2] - 3.0F * k;
            part.xRot = -time * 0.6F * k;
            part.yRot = -time * 0.4F * k;
            part.zRot = 0.0F;
            return;
        }
        float wobble = (p.wob() + p.wob2() * kk) * Mth.sin(time * 0.9F + p.seed());
        part.x = p.p0()[0] + lerp(p.d1(), p.d2(), 0, kk);
        part.y = p.p0()[1] + lerp(p.d1(), p.d2(), 1, kk) - wobble;
        part.z = p.p0()[2] + lerp(p.d1(), p.d2(), 2, kk);
        part.xRot = lerp(p.r1(), p.r2(), 0, kk) - p.spin() * time * kk;
        part.yRot = lerp(p.r1(), p.r2(), 1, kk) - p.spin() * time * kk * 0.7F;
        part.zRot = lerp(p.r1(), p.r2(), 2, kk);
        part.xScale = lerp(p.s1(), p.s2(), 0, kk);
        part.yScale = lerp(p.s1(), p.s2(), 1, kk);
        part.zScale = lerp(p.s1(), p.s2(), 2, kk);
        if (p.phase() == 2) {
            part.visible = kk > 0.02F;
        } else if (p.phase() == 1) {
            part.visible = kk < 0.5F;
        }
    }

    /** Usado pela camada de brilho: a partir da metade da transformação o brilho da fase 2 entra. */
    public float getLastTransformProgress() {
        return this.lastTransformProgress;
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

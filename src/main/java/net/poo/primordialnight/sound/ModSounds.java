package net.poo.primordialnight.sound;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.poo.primordialnight.PrimordialNightMod;

/**
 * Centralized registry for custom sound effects (Boss roar, Void Slam impact, Phase 2 transition).
 *
 * Cada SoundEvent registrado aqui precisa de uma entrada com o mesmo nome em
 * assets/primordialnight/sounds.json, que diz quais arquivos .ogg tocar.
 *
 * Responsible: Dev 4
 * Reference: Forge-Tutorial-1.20.X-29-attackAnimation (ModSounds.java)
 */
public class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PrimordialNightMod.MOD_ID);

    // Rugido do Ymã-Pytũ: toca quando ele termina a fala de invocação e na ruptura da fúria
    public static final RegistryObject<SoundEvent> YMA_PYTU_ROAR = registerSoundEvent("yma_pytu.roar");

    // Transição para a fase 2 (fúria): toca no início da animação ENRAGE
    public static final RegistryObject<SoundEvent> YMA_PYTU_PHASE_TRANSITION = registerSoundEvent("yma_pytu.phase_transition");

    // Impacto do Pisão Abissal (VoidSlamAttack)
    public static final RegistryObject<SoundEvent> YMA_PYTU_STOMP = registerSoundEvent("yma_pytu.stomp");

    /**
     * Cria um SoundEvent de alcance variável: o alcance acompanha o volume usado no playSound,
     * então um volume 3.0F é ouvido mais longe que 1.0F (bom para o boss, que é enorme).
     */
    private static RegistryObject<SoundEvent> registerSoundEvent(String name) {
        return SOUND_EVENTS.register(name,
                () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(PrimordialNightMod.MOD_ID, name)));
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}

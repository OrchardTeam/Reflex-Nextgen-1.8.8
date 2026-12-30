package traben.entity_texture_features.features.property_reading;

import java.util.Set;
import net.lax1dude.eaglercraft.v1_8.EaglercraftUUID;

import net.minecraft.entity.Entity;

public interface VariantSuffixProvider {

    boolean entityCanUpdate(EaglercraftUUID uuid);

    Set<Integer> getAllSuffixes();

    int size();

    int getSuffixForEntity(Entity entity);
}

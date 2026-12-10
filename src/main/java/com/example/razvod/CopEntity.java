package com.example.razvod;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.world.World;

public class CopEntity extends IronGolemEntity {
    public CopEntity(EntityType<? extends IronGolemEntity> type, World world) { super(type, world); }

    @Override
    public void tick() {
        super.tick();
        if (age > 6000) discard();
    }
}

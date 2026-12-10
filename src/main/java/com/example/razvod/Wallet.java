package com.example.razvod;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

public class Wallet extends PersistentState {
    int money;
    int suspicion;

    static Wallet get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(nbt -> {
            Wallet w = new Wallet();
            w.money = nbt.getInt("money");
            w.suspicion = nbt.getInt("suspicion");
            return w;
        }, Wallet::new, "razvod_wallet");
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putInt("money", money);
        nbt.putInt("suspicion", suspicion);
        return nbt;
    }
}

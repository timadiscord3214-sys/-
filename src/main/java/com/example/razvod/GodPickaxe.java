package com.example.razvod;

import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ToolMaterials;

public class GodPickaxe extends PickaxeItem {
    public GodPickaxe(Settings settings) { super(ToolMaterials.NETHERITE, 1, -2.8f, settings); }

    @Override
    public float getMiningSpeedMultiplier(ItemStack stack, BlockState state) { return 10000f; }
}

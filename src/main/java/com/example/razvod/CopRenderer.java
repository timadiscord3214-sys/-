package com.example.razvod;

import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.util.Identifier;

public class CopRenderer extends MobEntityRenderer<CopEntity, BipedEntityModel<CopEntity>> {
    private static final Identifier TEXTURE = new Identifier("razvod", "textures/entity/cop.png");

    public CopRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.ZOMBIE)), 0.5f);
    }

    @Override
    public Identifier getTexture(CopEntity entity) { return TEXTURE; }
}

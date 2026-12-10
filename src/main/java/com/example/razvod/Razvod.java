package com.example.razvod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.Map;
import java.util.UUID;

public class Razvod implements ModInitializer {
    public static final Identifier ACTION = new Identifier("razvod", "action");
    public static final Identifier STATE = new Identifier("razvod", "state");

    public static final Item PHONE = new PhoneItem(new Item.Settings().maxCount(1));
    public static final Item GOD_PICKAXE = new GodPickaxe(new Item.Settings().fireproof());

    /** Задаётся на клиенте: открывает экран телефона. */
    public static Runnable openScreen = null;

    public static final EntityType<CopEntity> COP = EntityType.Builder
        .create(CopEntity::new, SpawnGroup.MISC).setDimensions(0.6f, 1.95f).maxTrackingRange(10).build("cop");

    private static final Random RND = new Random();

    private static final int DOUBT_ON_MISTAKE = 35;  // на сколько растёт сомнение при ошибке
    private static final int DOUBT_ON_RIGHT = 10;     // на сколько падает при верном ответе
    private static final int PAY_DIVIDER = 5;         // верный ответ платит pay / 5

    private static class Call {
        final int client;
        int round = 0, mistakes = 0, correct = 0, doubt = 0;
        int[] scenes;
        String line = "";
        final String[] opts = new String[3];
        Call(int client) { this.client = client; }
    }

    private static final Map<UUID, Call> CALLS = new HashMap<>();

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, new Identifier("razvod", "phone"), PHONE);
        Registry.register(Registries.ITEM, new Identifier("razvod", "god_pickaxe"), GOD_PICKAXE);
        Registry.register(Registries.ENTITY_TYPE, new Identifier("razvod", "cop"), COP);
        FabricDefaultAttributeRegistry.register(COP, IronGolemEntity.createIronGolemAttributes()
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 6.0)
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 50.0));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> {
            e.add(PHONE);
            e.add(GOD_PICKAXE);
        });

        ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buf, sender) -> {
            String action = buf.readString(64);
            server.execute(() -> handle(player, action));
        });

        // Каждые полсекунды: убираем выброшенные телефоны и выдаём телефон тем, у кого его нет
        // (это же даёт телефон при первом заходе в мир и после смерти).
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 10 != 0) return;
            for (ServerWorld world : server.getWorlds()) {
                for (ItemEntity e : world.getEntitiesByType(EntityType.ITEM, i -> i.getStack().isOf(PHONE))) {
                    e.discard();
                }
            }
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (!p.isAlive() || hasPhone(p)) continue;
                p.getInventory().insertStack(new ItemStack(PHONE));
            }
        });
    }

    private static boolean hasPhone(ServerPlayerEntity p) {
        return p.getInventory().contains(new ItemStack(PHONE))
            || p.currentScreenHandler.getCursorStack().isOf(PHONE);
    }

    private static int num(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return -1; }
    }

    private static void prepare(Call c) {
        String[][] sc = Data.CLIENTS[c.client].scenes();
        int s = c.scenes[c.round];
        c.line = sc[s][0];
        String right = sc[s][1];
        int other;
        do { other = RND.nextInt(sc.length); } while (other == s);
        List<String> list = new ArrayList<>();
        list.add(right);
        list.add(sc[other][1]);
        list.add(Data.BAD[RND.nextInt(Data.BAD.length)]);
        Collections.shuffle(list, RND);
        for (int i = 0; i < 3; i++) c.opts[i] = list.get(i);
        c.correct = list.indexOf(right);
    }

    private static void handle(ServerPlayerEntity p, String action) {
        if (!hasPhone(p)) return;
        Wallet w = Wallet.get(p.getServer());
        String msg = "";

        if (action.startsWith("call:")) {
            int id = num(action.substring(5));
            if (id >= 0 && id < Data.CLIENTS.length) {
                Call c = new Call(id);
                List<Integer> idx = new ArrayList<>();
                for (int i = 0; i < Data.CLIENTS[id].scenes().length; i++) idx.add(i);
                Collections.shuffle(idx, RND);
                c.scenes = new int[idx.size()];
                for (int i = 0; i < idx.size(); i++) c.scenes[i] = idx.get(i);
                prepare(c);
                CALLS.put(p.getUuid(), c);
            }
        } else if (action.equals("hangup")) {
            CALLS.remove(p.getUuid());
        } else if (action.startsWith("say:")) {
            int n = num(action.substring(4));
            Call c = CALLS.get(p.getUuid());
            if (c == null || n < 0 || n > 2) {
                msg = "§7Сначала позвони клиенту.";
            } else {
                Data.Client cl = Data.CLIENTS[c.client];
                boolean ended = false;
                if (n == c.correct) {
                    int per = Math.max(1, cl.pay() / PAY_DIVIDER);
                    w.money += per;
                    c.correct++;
                    c.doubt = Math.max(0, c.doubt - DOUBT_ON_RIGHT);
                    msg = "§aВерно! +" + per + " монет.";
                } else {
                    c.mistakes++;
                    c.doubt += DOUBT_ON_MISTAKE;
                    w.suspicion += 25;
                    msg = "§c" + cl.name() + " засомневался. Подозрение растёт!";
                    if (w.suspicion >= 100) {
                        police(p, w);
                        msg += " §4Приехал участковый! Половина монет конфискована.";
                        ended = true;
                    } else if (c.doubt >= 100) {
                        msg = "§c" + cl.name() + " раскусил обман и бросает трубку!";
                        ended = true;
                    }
                }
                if (!ended) {
                    c.round++;
                    if (c.round >= c.scenes.length) {
                        ended = true;
                        int bonus = cl.pay();
                        w.money += bonus;
                        msg += " §6" + cl.name() + " выговорился и доволен! Бонус +" + bonus;
                    } else {
                        prepare(c);
                    }
                }
                if (ended) CALLS.remove(p.getUuid());
                w.markDirty();
            }
        } else if (action.startsWith("buy:")) {
            String pid = action.substring(4);
            for (Data.Product pr : Data.SHOP) {
                if (!pr.id().equals(pid)) continue;
                if (w.money < pr.price()) { msg = "§cНе хватает монет."; break; }
                ItemStack stack = giveFor(pid);
                if (stack == null) break;
                w.money -= pr.price();
                w.markDirty();
                p.giveItemStack(stack);
                msg = "§bКуплено: " + pr.name() + "!";
                break;
            }
        }
        sync(p, w, msg);
    }

    private static ItemStack giveFor(String id) {
        return switch (id) {
            case "god_pickaxe" -> new ItemStack(GOD_PICKAXE);
            default -> null;
        };
    }

    private static void police(ServerPlayerEntity p, Wallet w) {
        w.suspicion = 0;
        w.money /= 2;
        CopEntity cop = COP.create(p.getServerWorld());
        if (cop == null) return;
        cop.refreshPositionAndAngles(p.getX() + 3, p.getY(), p.getZ(), 0, 0);
        cop.setCustomName(Text.literal("Кубический участковый"));
        cop.setAngryAt(p.getUuid());
        cop.chooseRandomAngerTime();
        cop.setTarget(p);
        p.getServerWorld().spawnEntity(cop);
    }

    private static void sync(ServerPlayerEntity p, Wallet w, String msg) {
        Call c = CALLS.get(p.getUuid());
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeInt(w.money);
        buf.writeInt(w.suspicion);
        buf.writeInt(c == null ? -1 : c.client);
        buf.writeInt(c == null ? 0 : c.doubt);
        buf.writeString(c == null ? "" : c.line);
        for (int i = 0; i < 3; i++) buf.writeString(c == null ? "" : c.opts[i]);
        buf.writeString(msg);
        ServerPlayNetworking.send(p, STATE, buf);
    }
}

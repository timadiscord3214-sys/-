package com.example.razvod;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class PhoneScreen extends Screen {
    private enum Page { HOME, CALLS, SHOP }
    private record App(String name, String icon, Page page) {}

    private static final App[] APPS = {
        new App("Звонок", "app_call", Page.CALLS),
        new App("Магазин", "app_shop", Page.SHOP),
        new App("Задания", "app_tasks", null),
        new App("Достижения", "app_trophy", null),
        new App("Офис", "app_office", null)
    };

    private static final int W = 300, H = 250;
    private static int money, suspicion, dialog = -1, doubt;
    private static String line = "", message = "";
    private static String[] opts = {"", "", ""};

    private Page page = Page.HOME;

    public PhoneScreen() { super(Text.literal("Телефон")); }

    static void send(String action) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(action);
        ClientPlayNetworking.send(Razvod.ACTION, buf);
    }

    static void update(int m, int s, int d, int r, String l, String[] o, String msg) {
        money = m; suspicion = s; dialog = d; doubt = r; line = l; opts = o; message = msg;
        if (MinecraftClient.getInstance().currentScreen instanceof PhoneScreen ps) {
            if (d >= 0) ps.page = Page.CALLS;
            ps.build();
        }
    }

    @Override
    protected void init() { build(); }

    @Override
    public boolean shouldPause() { return false; }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    private ButtonWidget btn(int x, int y, int w, String text, ButtonWidget.PressAction action) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(text), action).dimensions(x, y, w, 20).build();
        addDrawableChild(b);
        return b;
    }

    private void go(Page p) { page = p; build(); }

    private void build() {
        clearChildren();
        int x = left() + 10;
        int bw = W - 20;

        switch (page) {
            case HOME -> {
                for (int i = 0; i < APPS.length; i++) {
                    App a = APPS[i];
                    int bx = left() + 30 + (i % 3) * 82;
                    int by = top() + 90 + (i / 3) * 72;
                    ButtonWidget b = ButtonWidget.builder(Text.empty(), btn -> { if (a.page() != null) go(a.page()); })
                        .dimensions(bx, by, 76, 64).build();
                    b.active = a.page() != null;
                    addDrawableChild(b);
                }
            }
            case CALLS -> {
                if (dialog >= 0 && dialog < Data.CLIENTS.length) {
                    int y = top() + 130;
                    for (int i = 0; i < 3; i++) {
                        final int n = i;
                        btn(x, y + i * 24, bw, opts[i], b -> send("say:" + n));
                    }
                    btn(x, y + 80, bw, "§cПоложить трубку", b -> send("hangup"));
                } else {
                    int y = top() + 90;
                    for (int i = 0; i < Data.CLIENTS.length; i++) {
                        final int n = i;
                        btn(x, y + i * 24, bw, "Позвонить: " + Data.CLIENTS[i].name(), b -> send("call:" + n));
                    }
                    btn(x, y + Data.CLIENTS.length * 24 + 8, bw, "Назад", b -> go(Page.HOME));
                }
            }
            case SHOP -> {
                int y = top() + 90;
                for (int i = 0; i < Data.SHOP.length; i++) {
                    Data.Product pr = Data.SHOP[i];
                    btn(x, y + i * 24, bw, pr.name() + " - " + pr.price() + " монет", b -> send("buy:" + pr.id()));
                }
                btn(x, y + Data.SHOP.length * 24 + 8, bw, "Назад", b -> go(Page.HOME));
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx);
        int x0 = left(), y0 = top();
        ctx.fill(x0, y0, x0 + W, y0 + H, 0xFF15151A);
        ctx.fill(x0 + 4, y0 + 4, x0 + W - 4, y0 + H - 4, 0xFF1B2A44);
        ctx.drawCenteredTextWithShadow(textRenderer, "Телефон", width / 2, y0 + 10, 0xFFFFFF);
        ctx.drawText(textRenderer, "Монеты: " + money, x0 + 12, y0 + 24, 0xFFD700, true);
        ctx.drawText(textRenderer, "Подозрение: " + suspicion + "/100", x0 + 12, y0 + 36, 0xFF8080, true);
        ctx.fill(x0 + 12, y0 + 48, x0 + W - 12, y0 + 54, 0xFF000000);
        ctx.fill(x0 + 12, y0 + 48, x0 + 12 + (W - 24) * Math.min(100, suspicion) / 100, y0 + 54, 0xFFE03030);
        if (!message.isEmpty()) {
            ctx.drawTextWrapped(textRenderer, Text.literal(message), x0 + 12, y0 + 60, W - 24, 0xFFFFFF);
        }
        if (page == Page.CALLS && dialog >= 0 && dialog < Data.CLIENTS.length) {
            ctx.drawText(textRenderer, "§6" + Data.CLIENTS[dialog].name() + " §7| сомнение: " + doubt + "/100",
                x0 + 12, y0 + 82, 0xFFFFFF, true);
            ctx.fill(x0 + 12, y0 + 93, x0 + W - 12, y0 + 97, 0xFF000000);
            ctx.fill(x0 + 12, y0 + 93, x0 + 12 + (W - 24) * Math.min(100, doubt) / 100, y0 + 97, 0xFFFFA020);
            ctx.drawTextWrapped(textRenderer, Text.literal("§e" + line), x0 + 12, y0 + 101, W - 24, 0xFFFFFF);
        }

        super.render(ctx, mouseX, mouseY, delta);

        if (page == Page.HOME) {
            for (int i = 0; i < APPS.length; i++) {
                App a = APPS[i];
                int bx = x0 + 30 + (i % 3) * 82;
                int by = y0 + 90 + (i / 3) * 72;
                ctx.drawTexture(new Identifier("razvod", "textures/gui/" + a.icon() + ".png"),
                    bx + 22, by + 8, 32, 32, 0f, 0f, 16, 16, 16, 16);
                if (a.page() == null) ctx.fill(bx + 22, by + 8, bx + 54, by + 40, 0x99000000);
                ctx.drawCenteredTextWithShadow(textRenderer, a.name(), bx + 38, by + 48,
                    a.page() == null ? 0x888888 : 0xFFFFFF);
            }
        }
    }
}

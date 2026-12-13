package com.skysquid.utils.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.skysquid.utils.Net;
import com.skysquid.utils.SkySquidMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;

/** Círculo que se cierra: hay que pulsar la tecla mostrada cuando el aro blanco esté en la zona roja. */
public class QteScreen extends Screen {
    private static final float OUTER = 62, ZONE_OUT = 40, ZONE_IN = 26, END = 14;

    private final Net.DuelStart duel;
    private final long start = Util.getMillis();
    private int reported;            // rondas ya enviadas
    private int mine, rival;
    private String feedback = "";
    private long closeAt;
    private Boolean won;

    public QteScreen(Net.DuelStart duel) {
        super(Component.literal("Forcejeo"));
        this.duel = duel;
    }

    private long elapsed() { return Util.getMillis() - start - duel.countdownTicks() * 50L; }
    private long slot() { return duel.slotTicks() * 50L; }
    private static float radius(float t) { return OUTER + (END - OUTER) * t; }

    public void score(int mine, int rival) { this.mine = mine; this.rival = rival; }

    public void end(boolean won) {
        this.won = won;
        closeAt = Util.getMillis() + 1200;
    }

    public boolean finished() { return won != null && Util.getMillis() >= closeAt; }

    private void report(boolean hit) {
        Net.toServer(new Net.Press(duel.duel(), reported, hit));
        reported++;
        feedback = hit ? "§a¡BIEN!" : "§cFALLO";
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.playSound(hit ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 1f);
        }
    }

    /** Las rondas que se dejan pasar cuentan como fallo. */
    @Override
    public void tick() {
        while (won == null && reported < duel.keys().length() && elapsed() >= (reported + 1) * slot()) report(false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        long t = elapsed();
        if (won != null || t < 0 || keyCode < 'A' || keyCode > 'Z') return true;
        int round = (int) (t / slot());
        if (round != reported || round >= duel.keys().length()) return true;   // un intento por ronda
        float r = radius((t % slot()) / (float) slot());
        report(keyCode == duel.keys().charAt(round) && r <= ZONE_OUT + 2 && r >= ZONE_IN - 2);
        return true;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics ctx, int mouseX, int mouseY, float delta) {
        int cx = width / 2, cy = height * 2 / 3;
        ctx.drawCenteredString(font, "Tú " + mine + "  -  " + rival + " " + duel.rival(), cx, cy - 82, 0xFFFFFF);
        if (won != null) {
            ctx.drawCenteredString(font, won ? "§a§l¡GANASTE!" : "§c§lPERDISTE", cx, cy, 0xFFFFFF);
            return;
        }
        long t = elapsed();
        if (t < 0) {
            ctx.drawCenteredString(font, "§ePrepárate... " + (-t / 1000 + 1), cx, cy, 0xFFFFFF);
            return;
        }
        int round = (int) (t / slot());
        if (round >= duel.keys().length()) return;
        circle(ctx, cx, cy, OUTER, 0x70909098);
        circle(ctx, cx, cy, ZONE_OUT, 0xB0D05560);
        circle(ctx, cx, cy, ZONE_IN, 0xE0E8E8EC);
        if (round == reported) ring(ctx, cx, cy, radius((t % slot()) / (float) slot()));
        String key = String.valueOf(Character.toLowerCase(duel.keys().charAt(round)));
        RenderSystem.enableBlend();
        ctx.blit(new ResourceLocation(SkySquidMod.ID, "textures/gui/keys/" + key + ".png"),
                cx - 24, cy - 24, 48, 48, 0, 0, 60, 60, 60, 60);
        ctx.drawCenteredString(font, feedback, cx, cy + 68, 0xFFFFFF);
    }

    private static void circle(GuiGraphics ctx, int cx, int cy, float r, int color) {
        for (int y = (int) -r; y <= r; y++) {
            int x = (int) Math.sqrt(r * r - y * y);
            ctx.fill(cx - x, cy + y, cx + x, cy + y + 1, color);
        }
    }

    private static void ring(GuiGraphics ctx, int cx, int cy, float r) {
        for (int i = 0; i < 180; i++) {
            double a = Math.PI * 2 * i / 180;
            int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
            ctx.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFFFFF);
        }
    }
}

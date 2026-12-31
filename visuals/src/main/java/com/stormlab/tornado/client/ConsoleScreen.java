package com.stormlab.tornado.client;

import com.stormlab.tornado.Form;
import com.stormlab.tornado.Net;
import com.stormlab.tornado.Tornado;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import java.util.function.Consumer;

public class ConsoleScreen extends Screen {
    private static final String[] TABS = {"TORNADO", "INTENSITY", "ФОРМЫ", "WEATHER", "PHYSICS", "SOUND", "SETTINGS"};
    private static final String[] Q = {"LOW", "MEDIUM", "HIGH", "ULTRA"};
    private static Tornado draft = new Tornado();
    private static int tab = 0;
    private int left, top, w, cell, row;

    public ConsoleScreen() { super(Component.literal("Tornado Console")); }

    @Override
    protected void init() {
        w = Math.min(width - 8, 380);
        left = (width - w) / 2;
        top = Math.max(2, (height - 196) / 2);
        cell = (w - 92) / 2;
        row = 0;
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            button(left + 4, top + 20 + i * 21, 76, (tab == i ? "§b▶ " : "") + TABS[i], () -> tab = n);
        }
        switch (tab) {
            case 0 -> {
                slider("Ветер м/с", 30, 140, draft.wind, v -> draft.wind = v);
                slider("Ширина", 4, 100, draft.width, v -> draft.width = v);
                slider("Высота", 40, 180, draft.height, v -> draft.height = v);
                slider("Длительн. с", 30, 1800, draft.duration, v -> draft.duration = v.intValue());
                slider("Курс °", 0, 360, draft.direction, v -> draft.direction = v);
                slider("Скорость хода", 0, 12, draft.move, v -> draft.move = v);
                slider("Радиус разруш.", 4, 100, draft.damageRadius, v -> draft.damageRadius = v);
                action("Взять у активного", () -> {
                    Tornado t = ClientState.nearest();
                    if (t != null) draft = Tornado.load(t.save());
                });
            }
            case 1 -> {
                for (int i = 0; i <= 5; i++) {
                    int n = i;
                    action((draft.ef == i ? "§e● " : "") + "EF" + i, () -> draft.preset(n));
                }
            }
            case 2 -> formsTab();
            case 3 -> {
                action("Дождь и гроза: " + on(draft.rain), () -> draft.rain = !draft.rain);
                slider("Молнии", 0, 3, draft.lightning, v -> draft.lightning = v);
                slider("Пыль", 0, 2, draft.dust, v -> draft.dust = v);
                action("Тёмное небо: " + on(ClientSetup.SKY.get()), () -> flip(ClientSetup.SKY));
                action("Начать грозу", () -> Net.send(Net.STORM, draft));
                action("Ясная погода", () -> Net.send(Net.CLEAR, draft));
            }
            case 4 -> {
                action("Разрушения: " + on(draft.destroy), () -> draft.destroy = !draft.destroy);
                slider("Блоков за шаг", 1, 150, draft.budget, v -> draft.budget = v.intValue());
                slider("Притяжение", 0, 3, draft.pull, v -> draft.pull = v);
                slider("Подъём", 0, 3, draft.lift, v -> draft.lift = v);
                slider("Изгиб воронки", 0, 2, draft.wobble, v -> draft.wobble = v);
            }
            case 5 -> {
                config("Общая %", ClientSetup.VOLUME);
                config("Рёв %", ClientSetup.ROAR_VOL);
                config("Эффекты %", ClientSetup.FX_VOL);
                action("Сирена: " + on(ClientSetup.SIREN.get()), () -> flip(ClientSetup.SIREN));
            }
            default -> {
                action("Графика: " + Q[ClientSetup.QUALITY.get()], () -> {
                    ClientSetup.QUALITY.set((ClientSetup.QUALITY.get() + 1) % 4);
                    ClientSetup.QUALITY.save();
                });
                action("Радар (R): " + on(ClientSetup.RADAR.get()), () -> flip(ClientSetup.RADAR));
                config("Тряска камеры", ClientSetup.SHAKE);
                config("Дальность", ClientSetup.VIEW);
                action("Объём. облака: " + on(ClientSetup.VOLUMETRIC.get()), () -> flip(ClientSetup.VOLUMETRIC));
                action("Облака мира мода: " + on(ClientSetup.REPLACE_CLOUDS.get()), () -> flip(ClientSetup.REPLACE_CLOUDS));
                action("Панель: K (можно изменить в Управлении)", () -> {});
            }
        }
        String[] names = {"§aСОЗДАТЬ", "§bПРИМЕНИТЬ", "§eСТОП/ПУСК", "§cУДАЛИТЬ"};
        int bw = (w - 8) / 4;
        for (int i = 0; i < 4; i++) {
            int type = i;
            addRenderableWidget(Button.builder(Component.literal(names[i]), b -> Net.send(type, draft))
                    .bounds(left + 4 + i * bw, top + 172, bw - 2, 20).build());
        }
    }

    /** Вкладка форм: три колонки, все формы видны сразу. */
    private void formsTab() {
        Form[] forms = Form.values();
        int bw = (w - 90) / 3;
        for (int i = 0; i <= forms.length; i++) {
            int x = left + 86 + (i % 3) * bw, y = top + 19 + (i / 3) * 20;
            if (i == forms.length) {
                button(x, y, bw - 2, "§bСлучайный", () -> {
                    draft.preset((int) (Math.random() * 6));
                    draft.form = forms[(int) (Math.random() * forms.length)];
                    draft.direction = (float) (Math.random() * 360);
                });
            } else {
                Form f = forms[i];
                button(x, y, bw - 2, (draft.form == f ? "§e● " : "") + f.title, () -> draft.form = f);
            }
        }
    }

    private static String on(boolean b) { return b ? "§aВКЛ" : "§7ВЫКЛ"; }

    private static void flip(ForgeConfigSpec.BooleanValue v) { v.set(!v.get()); v.save(); }

    private void button(int x, int y, int bw, String text, Runnable r) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> { r.run(); rebuildWidgets(); })
                .bounds(x, y, bw, 20).build());
    }

    private int nx() { return left + 86 + (row % 2) * (cell + 2); }
    private int ny() { return top + 20 + (row / 2) * 22; }

    private void action(String text, Runnable r) {
        button(nx(), ny(), cell, text, r);
        row++;
    }

    private void slider(String name, float min, float max, float cur, Consumer<Float> set) {
        addRenderableWidget(new AbstractSliderButton(nx(), ny(), cell, 20, Component.empty(), (cur - min) / (max - min)) {
            { updateMessage(); }
            private float val() { return min + (float) value * (max - min); }
            @Override protected void updateMessage() {
                setMessage(Component.literal(name + ": " + (max <= 3 ? String.format("%.1f", val()) : String.valueOf(Math.round(val())))));
            }
            @Override protected void applyValue() { set.accept(val()); }
        });
        row++;
    }

    private void config(String name, ForgeConfigSpec.IntValue v) {
        boolean view = v == ClientSetup.VIEW;
        slider(name, view ? 200 : 0, view ? 1200 : 100, v.get(), x -> { v.set(Math.round(x)); v.save(); });
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fill(left, top, left + w, top + 196, 0xE00A121C);
        g.fill(left, top, left + w, top + 16, 0xFF12324A);
        g.fill(left, top + 16, left + w, top + 17, 0xFF30D0FF);
        g.drawString(font, "◉ STORM CONSOLE", left + 6, top + 4, 0xFF80E8FF);
        Tornado t = ClientState.nearest();
        String status = t == null ? "нет активных" : "EF" + t.ef + " " + t.form.title + (t.stopped ? " (стоит)" : "");
        g.drawString(font, status, left + w - font.width(status) - 6, top + 4, t == null ? 0xFF90A0B0 : 0xFFFFC040);
        // индикатор интенсивности
        for (int i = 0; i < 6; i++)
            g.fill(left + 86 + i * 18, top + 164, left + 102 + i * 18, top + 169, i <= draft.ef ? 0xFF40E060 + i * 0x200000 - i * i * 0x800 : 0xFF303840);
        g.drawString(font, "EF" + draft.ef + " · " + draft.form.title, left + 200, top + 162, 0xFFC0D0E0);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

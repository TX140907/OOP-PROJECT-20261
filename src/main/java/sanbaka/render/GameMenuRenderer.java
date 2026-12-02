package sanbaka.render;

import sanbaka.model.*;
import sanbaka.state.GameState;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.VolatileImage;

/** Vẽ menu chính, chọn cảnh, tạm dừng và hướng dẫn. */
public class GameMenuRenderer extends GameRoadRenderer {
    private VolatileImage backdropCache;
    private Image cachedBackdropSource;
    private long cachedBackdropVersion = Long.MIN_VALUE;

    void drawMenuIcon(Graphics2D g, String id, double cx, double cy, Color c) {
        Stroke old = g.getStroke();
        g.setColor(c);
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (id) {
            case "play":
            case "resume":
                poly(g, cx - 6, cy - 10, cx - 6, cy + 10, cx + 10, cy);
                break;
            case "scenes":
                for (int i = 0; i < 3; i++) {
                    g.fill(new Ellipse2D.Double(cx - 11, cy - 9 + i * 8, 3.6, 3.6));
                    g.draw(new Line2D.Double(cx - 4, cy - 7.2 + i * 8, cx + 11, cy - 7.2 + i * 8));
                }
                break;
            case "chars":
                g.fill(new Ellipse2D.Double(cx - 5, cy - 11, 10, 10));
                g.fill(new Arc2D.Double(cx - 10, cy + 1, 20, 18, 0, 180, Arc2D.PIE));
                break;
            case "howto":
                g.draw(new Ellipse2D.Double(cx - 8, cy - 8, 16, 16));
                g.draw(new Ellipse2D.Double(cx - 3, cy - 3, 6, 6));
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4;
                    g.draw(new Line2D.Double(cx + Math.cos(a) * 9, cy + Math.sin(a) * 9,
                            cx + Math.cos(a) * 12, cy + Math.sin(a) * 12));
                }
                break;
            default:
                poly(g, cx - 12, cy - 1, cx, cy - 12, cx + 12, cy - 1);
                g.fill(new Rectangle2D.Double(cx - 8, cy - 1, 16, 12));
                break;
        }
        g.setStroke(old);
    }
    void menuButton(Graphics2D g, String id, String label, String sub, int idx, double x, double y, double w, double h) {
        addBtn(id, x, y, w, h, idx);
        boolean sel = isHover(x, y, w, h)
                || (screen == PAUSE && menuKeyboardActive && menuSel == idx);
        g.setColor(new Color(27, 36, 53, 70));
        g.fill(new RoundRectangle2D.Double(x + 3, y + 6, w, h, h, h));
        g.setColor(sel ? PINK : new Color(255, 255, 255, 242));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, h, h));
        g.setColor(sel ? new Color(255, 255, 255, 70) : new Color(255, 232, 238));
        g.fill(new Ellipse2D.Double(x + 9, y + 9, h - 18, h - 18));
        drawMenuIcon(g, id, x + h / 2, y + h / 2, sel ? Color.WHITE : PINK);
        g.setFont(new Font("Dialog", Font.BOLD, 21));
        g.setColor(sel ? Color.WHITE : INK);
        double ty = sub == null ? y + h / 2 + 8 : y + h * 0.45;
        g.drawString(label, (float) (x + h + 4), (float) ty);
        if (sub != null) {
            g.setFont(new Font("Dialog", Font.PLAIN, 13));
            g.setColor(sel ? new Color(255, 255, 255, 230) : new Color(110, 116, 130));
            g.drawString(sub, (float) (x + h + 4), (float) (ty + 20));
        }
    }
    void drawBackButton(Graphics2D g) {
        double x = 20, y = 16, s = 46;
        addBtn("back", x, y, s, s, -1);
        boolean hv = !clearProgressDialog && isHover(x, y, s, s);
        g.setColor(new Color(27, 36, 53, 60));
        g.fill(new Ellipse2D.Double(x + 2, y + 4, s, s));
        g.setColor(hv ? PINK : new Color(255, 255, 255, 245));
        g.fill(new Ellipse2D.Double(x, y, s, s));
        g.setColor(hv ? Color.WHITE : INK);
        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D.Double chevron = new Path2D.Double();
        chevron.moveTo(x + 28, y + 13);
        chevron.lineTo(x + 18, y + 23);
        chevron.lineTo(x + 28, y + 33);
        g.draw(chevron);
        g.setStroke(old);
    }

    void drawPauseButton(Graphics2D g) {
        drawPauseButton(g, 648);
    }

    void drawPauseButton(Graphics2D g, double x) {
        double y = 22, s = 42;
        addBtn("pause", x, y, s, s, -1);
        boolean hv = isHover(x, y, s, s);
        g.setColor(new Color(27, 36, 53, 70));
        g.fill(new Ellipse2D.Double(x + 2, y + 4, s, s));
        g.setColor(hv ? PINK : new Color(255, 255, 255, 238));
        g.fill(new Ellipse2D.Double(x, y, s, s));
        g.setColor(hv ? Color.WHITE : INK);
        g.fillRoundRect((int) x + 14, (int) y + 12, 5, 18, 3, 3);
        g.fillRoundRect((int) x + 23, (int) y + 12, 5, 18, 3, 3);
    }

    void drawSharpBackdrop(Graphics2D g, Image img) {
        if (img == null) return;
        GraphicsConfiguration configuration = getGraphicsConfiguration();
        if (configuration == null) {
            g.drawImage(img, 0, 0, W, H, null);
            return;
        }

        boolean animatedBackdrop = img == dialogBackground;
        long version = animatedBackdrop ? dialogBackgroundVersion : 0;
        int validation = backdropCache == null
                ? VolatileImage.IMAGE_INCOMPATIBLE : backdropCache.validate(configuration);
        if (validation == VolatileImage.IMAGE_INCOMPATIBLE) {
            if (backdropCache != null) backdropCache.flush();
            backdropCache = configuration.createCompatibleVolatileImage(W, H, Transparency.OPAQUE);
            cachedBackdropSource = null;
        }

        boolean refresh = validation == VolatileImage.IMAGE_RESTORED
                || cachedBackdropSource != img || cachedBackdropVersion != version;
        if (refresh) {
            do {
                Graphics2D cacheGraphics = backdropCache.createGraphics();
                cacheGraphics.setComposite(AlphaComposite.Src);
                cacheGraphics.setColor(Color.BLACK);
                cacheGraphics.fillRect(0, 0, W, H);
                cacheGraphics.setComposite(AlphaComposite.SrcOver);
                cacheGraphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                cacheGraphics.drawImage(img, 0, 0, W, H, null);
                cacheGraphics.dispose();
            } while (backdropCache.contentsLost());
            cachedBackdropSource = img;
            cachedBackdropVersion = version;
        }

        if (backdropCache.contentsLost()) {
            g.drawImage(img, 0, 0, W, H, null);
        } else {
            g.drawImage(backdropCache, 0, 0, W, H, null);
        }
    }

    void drawSoftBackground(Graphics2D g) {
        if (menuForegroundOnly) return;
        if (dialogBackground != null) {
            drawSharpBackdrop(g, dialogBackground);
            g.setColor(new Color(18, 22, 36, 145));
            g.fillRect(0, 0, W, H);
        } else {
            g.setPaint(new GradientPaint(0, 0, new Color(255, 232, 238), 0, H, new Color(255, 244, 233)));
            g.fillRect(0, 0, W, H);
            g.setColor(new Color(255, 255, 255, 110));
            g.fillOval(-80, 440, 360, 360);
            g.fillOval(720, -120, 380, 380);
        }
    }
    int unlockedCount() {
        int n = 0;
        for (int i = 0; i < scenes.size(); i++) if (sceneUnlocked(i)) n++;
        return n;
    }

    // ---------- màn hình chính ----------
    void drawTitleBackground(Graphics2D g) {
        boolean hasBg = dialogBackground != null;
        if (hasBg) {
            drawSharpBackdrop(g, dialogBackground);
            g.setPaint(new GradientPaint(0, 0, new Color(18, 22, 36, 160), 500, 0, new Color(18, 22, 36, 0)));
            g.fillRect(0, 0, 500, H);
        } else {
            g.setColor(new Color(255, 224, 231));
            g.fillRect(0, 0, W, H);
            g.setColor(new Color(255, 245, 233));
            g.fillOval(580, -130, 480, 480);
            g.setColor(new Color(255, 255, 255, 90));
            for (int i = 0; i < 7; i++) g.fillOval(50 + i * 150, 70 + (i % 2) * 70, 100, 60);
            drawSideBiker(g, 780, 330, 1.2);
        }
    }

    void drawTitle(Graphics2D g) {
        boolean hasBg = dialogBackground != null;
        if (!menuForegroundOnly) drawTitleBackground(g);
        g.setFont(new Font("Dialog", Font.BOLD, 46));
        if (hasBg) {
            g.setColor(new Color(0, 0, 0, 110));
            g.setFont(titleFont);
            g.drawString("TUẦN THI CỦA SVBK", 62, 122);
        }
        g.setColor(hasBg ? Color.WHITE : INK);
        g.drawString("TUẦN THI CỦA SVBK", 60, 120);
        g.setFont(new Font("Dialog", Font.PLAIN, 18));
        String[] sub = {"Một tuần thi, một lời hứa,", "    và một thằng bạn cùng phòng kỳ lạ."};
        for (int i = 0; i < 2; i++) {
            if (hasBg) {
                g.setColor(new Color(0, 0, 0, 110));
                g.drawString(sub[i], 62, 156 + i * 26);
            }
            g.setColor(hasBg ? new Color(255, 240, 244) : INK);
            g.drawString(sub[i], 60, 154 + i * 26);
        }
        menuSel = Math.max(0, Math.min(3, menuSel));
        String[] ids = {"play", "scenes", "chars", "howto"};
        String[] labels = {"Vào chơi", "Menu", "Giới thiệu nhân vật", "Cài đặt"};
        String[] subs = {playSubtitle(), "Chọn cảnh đã mở khóa để chơi lại",
                "Sanbaka, Thắng, Komori và chủ trọ", "Cài đặt game và hướng dẫn"};
        for (int i = 0; i < 4; i++) menuButton(g, ids[i], labels[i], subs[i], i, 60, 226 + i * 84, 410, 68);
        g.setFont(new Font("Dialog", Font.PLAIN, 13));
        g.setColor(hasBg ? new Color(255, 255, 255, 210) : new Color(110, 116, 130));
        g.drawString("Đã mở khóa " + unlockedCount() + " / " + scenes.size() + " cảnh", 62, 604);
    }

    // ---------- tạm dừng ----------
    void drawPauseBackground(Graphics2D g) {
        drawRoad(g);
    }

    void drawPause(Graphics2D g) {
        drawPauseBackground(g);
        g.setColor(new Color(20, 24, 38, 170));
        g.fillRect(0, 0, W, H);
        panel(g, 250, 96, 460, 448, new Color(255, 255, 255, 246));
        g.setColor(PINK);
        g.setFont(new Font("Dialog", Font.BOLD, 34));
        String t = "TẠM DỪNG";
        g.drawString(t, W / 2 - g.getFontMetrics().stringWidth(t) / 2, 158);
        g.setColor(new Color(110, 116, 130));
        g.setFont(new Font("Dialog", Font.PLAIN, 14));
        String s = "Nhấn Esc để tiếp tục";
        g.drawString(s, W / 2 - g.getFontMetrics().stringWidth(s) / 2, 182);
        menuSel = Math.max(0, Math.min(3, menuSel));
        String[] ids = {"resume", "scenes", "howto", "main"};
        String[] labels = {"Tiếp tục", "Menu", "Cài đặt", "Về màn hình chính"};
        String[] subs = {"Quay lại chặng đang chơi", "Chọn cảnh đã mở khóa", "Cài đặt game và hướng dẫn", "Thoát chặng này"};
        for (int i = 0; i < 4; i++) menuButton(g, ids[i], labels[i], subs[i], i, 280, 204 + i * 80, 400, 66);
    }

    // ---------- danh sách cảnh ----------
    void sceneIcon(Graphics2D g, int type, double cx, double cy, Color c) {
        g.setColor(c);
        if (type == SC_ROOM) {
            poly(g, cx - 12, cy - 1, cx, cy - 12, cx + 12, cy - 1);
            g.fill(new Rectangle2D.Double(cx - 8, cy - 1, 16, 12));
        } else if (type == SC_JAM) {
            g.fill(new RoundRectangle2D.Double(cx - 8, cy - 12, 16, 24, 8, 8));
            g.setColor(new Color(255, 255, 255, 190));
            g.fill(new Rectangle2D.Double(cx - 5, cy - 6, 10, 5));
            g.fill(new Rectangle2D.Double(cx - 5, cy + 4, 10, 4));
        } else if (type == SC_SECRET) {
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2;
                double sx = cx + Math.cos(a) * 9;
                double sy = cy + Math.sin(a) * 9;
                g.fill(new Ellipse2D.Double(sx - 2.5, sy - 2.5, 5, 5));
            }
            g.draw(new Ellipse2D.Double(cx - 4, cy - 4, 8, 8));
        } else {
            poly(g, cx - 15, cy - 4, cx, cy - 12, cx + 15, cy - 4, cx, cy + 4);
            g.fill(new RoundRectangle2D.Double(cx - 8, cy, 16, 9, 4, 4));
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(cx + 13, cy - 3, cx + 13, cy + 8));
            g.setStroke(new BasicStroke(1f));
        }
    }
    void lockIcon(Graphics2D g, double cx, double cy, Color c) {
        g.setColor(c);
        g.fill(new RoundRectangle2D.Double(cx - 9, cy - 3, 18, 14, 4, 4));
        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke(2.6f));
        g.draw(new Arc2D.Double(cx - 6, cy - 12, 12, 16, 0, 180, Arc2D.OPEN));
        g.setStroke(old);
    }
    void sceneCard(Graphics2D g, int si, double x, double y, double w, double h) {
        Scene s = scenes.get(si);
        boolean open = sceneUnlocked(si);
        if (open) addBtn("scene:" + si, x, y, w, h, -1);
        boolean hv = open && !secretHintDialog && isHover(x, y, w, h);
        g.setColor(new Color(27, 36, 53, 45));
        g.fill(new RoundRectangle2D.Double(x + 3, y + 5, w, h, 22, 22));
        g.setColor(!open ? new Color(226, 228, 236) : hv ? PINK : new Color(255, 255, 255, 245));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 22, 22));
        g.setColor(!open ? new Color(206, 210, 222) : hv ? new Color(255, 255, 255, 70) : new Color(255, 232, 238));
        g.fill(new Ellipse2D.Double(x + 10, y + 10, h - 20, h - 20));
        if (open) sceneIcon(g, s.type, x + h / 2, y + h / 2, hv ? Color.WHITE : PINK);
        else lockIcon(g, x + h / 2, y + h / 2, new Color(130, 136, 152));
        g.setFont(new Font("Dialog", Font.BOLD, 19));
        g.setColor(!open ? new Color(140, 146, 162) : hv ? Color.WHITE : INK);
        g.drawString(open || s.type == SC_SECRET ? s.name : "???", (float) (x + h + 2), (float) (y + h * 0.46));
        g.setFont(new Font("Dialog", Font.PLAIN, 13));
        g.setColor(!open ? new Color(150, 156, 172) : hv ? new Color(255, 255, 255, 230) : new Color(110, 116, 130));
        g.drawString(open ? "Nhấn để chơi" : "Chưa mở khóa", (float) (x + h + 2), (float) (y + h * 0.46 + 21));
        if (s.type == SC_SECRET) {
            // Thu nhỏ quanh góc dưới bên trái đã có: giữ nguyên x trái và y đáy.
            double ix = x + w + 6, iy = y, diameter = 14;
            addBtn("secret_info", ix, iy, diameter, diameter, -1);
            boolean infoHover = isHover(ix, iy, diameter, diameter);
            g.setColor(infoHover ? PINK : new Color(255, 255, 255, 245));
            g.fill(new Ellipse2D.Double(ix, iy, diameter, diameter));
            g.setColor(infoHover ? Color.WHITE : PINK);
            g.setStroke(new BasicStroke(1.3f));
            g.draw(new Ellipse2D.Double(ix, iy, diameter, diameter));
            g.setFont(new Font("Dialog", Font.BOLD, 10));
            FontMetrics infoMetrics = g.getFontMetrics();
            String infoLabel = "i";
            float infoX = (float) (ix + (diameter - infoMetrics.stringWidth(infoLabel)) / 2.0);
            float infoY = (float) (iy + diameter / 2.0
                    + (infoMetrics.getAscent() - infoMetrics.getDescent()) / 2.0);
            g.drawString(infoLabel, infoX, infoY);
            g.setStroke(new BasicStroke(1f));
        }
    }
    void drawScenes(Graphics2D g) {
        drawSoftBackground(g);
        drawBackButton(g);
        g.setColor(Color.WHITE);
        g.setFont(titleFont.deriveFont(Font.BOLD, 28f));
        g.drawString("MENU - CÁC CẢNH", 84, 50);
        g.setColor(new Color(238, 237, 246));
        g.setFont(new Font("Dialog", Font.PLAIN, 15));
        g.drawString("Đã mở khóa " + unlockedCount() + " / " + scenes.size()
                + " cảnh · Chọn một cảnh để bắt đầu từ đó", 84, 74);
        for (int d = 0; d < 5; d++) {
            int ry = 90 + d * 82;
            g.setFont(new Font("Dialog", Font.BOLD, 15));
            g.setColor(PINK);
            g.drawString(dayTitles[d], 60, ry + 16);
            int k = 0;
            for (int si = 0; si < scenes.size(); si++) {
                if (scenes.get(si).dayIdx != d) continue;
                int row = d == 4 && k >= 2 ? 1 : 0;
                int col = d == 4 ? k % 2 : k;
                sceneCard(g, si, 60 + col * 430, ry + 22 + row * 62, 400, 56);
                k++;
            }
        }
    }

    // ---------- hướng dẫn chơi ----------
    void keyCap(Graphics2D g, String label, double x, double y, double w, double h) {
        g.setColor(new Color(27, 36, 53, 60));
        g.fill(new RoundRectangle2D.Double(x, y + 4, w, h, 10, 10));
        g.setColor(Color.WHITE);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 10, 10));
        g.setColor(new Color(214, 218, 228));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Double(x, y, w, h, 10, 10));
        g.setStroke(new BasicStroke(1f));
        g.setColor(INK);
        g.setFont(new Font("Dialog", Font.BOLD, 17));
        g.drawString(label, (float) (x + w / 2 - g.getFontMetrics().stringWidth(label) / 2.0), (float) (y + h / 2 + 6));
    }

    private void button(Graphics2D g, String label, int x, int y, int w, int h) {
        g.setColor(new Color(27, 36, 53, 55));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 3, w, h, 12, 12));
        g.setColor(PINK);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
        g.setColor(Color.WHITE);
        g.setFont(new Font("Dialog", Font.BOLD, 15));
        g.drawString(label, x + (w - g.getFontMetrics().stringWidth(label)) / 2, y + h / 2 + 5);
    }

    void drawHowto(Graphics2D g) {
        drawSoftBackground(g);
        drawBackButton(g);
        g.setColor(Color.WHITE);
        g.setFont(titleFont.deriveFont(Font.BOLD, 28f));
        g.drawString("CÀI ĐẶT", 84, 50);
        g.setColor(PINK);
        g.fillRoundRect(84, 62, 150, 4, 4, 4);
        panel(g, 50, 84, 860, 224, new Color(255, 255, 255, 245));
        g.setColor(INK);
        g.setFont(new Font("Dialog", Font.BOLD, 17));
        g.drawString("ÂM LƯỢNG NHẠC", 170, 145);
        drawVolumeSlider(g, 360, 130, sanbaka.assets.SoundManager.getMusicVolume());
        g.setColor(INK);
        g.drawString("ÂM THANH KHÁC", 170, 197);
        drawVolumeSlider(g, 360, 182, sanbaka.assets.SoundManager.getEffectsVolume());
        button(g, "Xóa tiến độ chơi game", 330, 230, 300, 40);

        panel(g, 50, 310, 860, 268, new Color(255, 255, 255, 245));
        g.setColor(PINK);
        g.setFont(new Font("Dialog", Font.BOLD, 17));
        g.drawString("HƯỚNG DẪN", 80, 344);
        String[][] rows = {
            {"← →", "A D", "Đổi làn: sang trái / sang phải"},
            {"↑ ↓", "W S", "Đi lên / lùi xuống trên đường (lúc lái trực thăng: bay lên / xuống)"},
            {"Enter", "Space", "Tiếp tục hội thoại, chuyển cảnh"},
            {"Esc", "", "Tạm dừng khi đang chơi trên đường (hoặc bấm nút II)"}
        };
        for (int i = 0; i < rows.length; i++) {
            double ry = 360 + i * 48;
            double cx = 80;
            String[] parts = rows[i][0].split(" ");
            for (String p : parts) {
                double kw = p.length() > 2 ? 78 : 46;
                keyCap(g, p, cx, ry, kw, 36);
                cx += kw + 8;
            }
            if (!rows[i][1].isEmpty()) {
                g.setColor(new Color(150, 156, 172));
                g.setFont(new Font("Dialog", Font.BOLD, 14));
                g.drawString("hoặc", (float) cx + 2, (float) (ry + 24));
                cx += 48;
                for (String p : rows[i][1].split(" ")) {
                    double kw = p.length() > 2 ? 78 : 46;
                    keyCap(g, p, cx, ry, kw, 36);
                    cx += kw + 8;
                }
            }
            g.setColor(INK);
            g.setFont(new Font("Dialog", Font.PLAIN, 15));
            g.drawString(rows[i][2], 400, (float) (ry + 24));
        }
        g.setColor(MINT);
        g.setFont(new Font("Dialog", Font.BOLD, 16));
        String hint = "ENTER / SPACE  ·  QUAY LẠI";
        g.drawString(hint, W / 2 - g.getFontMetrics().stringWidth(hint) / 2, 626);
        if (clearProgressDialog) drawClearProgressDialog(g);
    }

    private void drawVolumeSlider(Graphics2D g, int x, int y, float value) {
        g.setColor(new Color(220, 224, 232));
        g.fillRoundRect(x, y, 420, 10, 10, 10);
        g.setColor(PINK);
        g.fillRoundRect(x, y, Math.round(420 * value), 10, 10, 10);
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(x + 420 * value - 9, y - 5, 20, 20));
        g.setColor(PINK);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(x + 420 * value - 9, y - 5, 20, 20));
        g.setStroke(new BasicStroke(1f));
    }

    private void drawClearProgressDialog(Graphics2D g) {
        g.setColor(new Color(20, 24, 38, 150));
        g.fillRect(0, 0, W, H);
        panel(g, 230, 238, 500, 190, Color.WHITE);
        g.setColor(INK);
        g.setFont(new Font("Dialog", Font.BOLD, 18));
        String prompt = "Bạn có chắc chắn muốn xóa tiến độ chơi game?";
        g.drawString(prompt, W / 2 - g.getFontMetrics().stringWidth(prompt) / 2, 300);
        modalButton(g, "Xóa", 340, 350, 130, 48);
        modalButton(g, "Hủy", 490, 350, 130, 48);
    }

    private void modalButton(Graphics2D g, String label, int x, int y, int w, int h) {
        boolean hovered = isHover(x, y, w, h);
        g.setColor(new Color(27, 36, 53, 55));
        g.fill(new RoundRectangle2D.Double(x + 2, y + 3, w, h, 12, 12));
        g.setColor(hovered ? PINK : Color.WHITE);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 12, 12));
        g.setColor(hovered ? Color.WHITE : PINK);
        g.setFont(new Font("Dialog", Font.BOLD, 15));
        g.drawString(label, x + (w - g.getFontMetrics().stringWidth(label)) / 2, y + h / 2 + 5);
    }

}





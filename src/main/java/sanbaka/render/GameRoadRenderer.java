package sanbaka.render;

import sanbaka.assets.ArtAssets;
import sanbaka.model.*;
import sanbaka.state.GameState;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.swing.*;

public class GameRoadRenderer extends GameCharacterRenderer {
    private static final Color[] GRASS_COLORS = {
        new Color(112, 169, 115), new Color(96, 146, 110), new Color(176, 198, 184),
        new Color(166, 172, 100), new Color(112, 169, 115)
    };
    private static final Color[] ASPHALT_COLORS = {
        new Color(84, 92, 104), new Color(74, 86, 104), new Color(104, 112, 124),
        new Color(98, 98, 102), new Color(84, 92, 104)
    };
    private static final LinearGradientPaint SUN_GLARE = new LinearGradientPaint(
        0, 0, 0, 250, new float[]{0f, 0.55f, 1f},
        new Color[]{new Color(255, 255, 255, 255), new Color(255, 255, 255, 232), new Color(255, 255, 255, 0)}
    );
    private static final BasicStroke STROKE_1F = new BasicStroke(1f);
    private static final BasicStroke STROKE_2F = new BasicStroke(2f);
    private static final BasicStroke STROKE_RAIN = new BasicStroke(1.6f);
    private static final BasicStroke STROKE_GUST = new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BasicStroke STROKE_DAMAGE = new BasicStroke(36f);
    private static final BasicStroke STROKE_HEAT_PULSE = new BasicStroke(28f);
    private static final BasicStroke STROKE_CRACK = new BasicStroke(1.2f);
    private static final double PREFINISH_SCENERY_CLEARANCE = 80.0;

    private final Path2D.Double rainPath = new Path2D.Double();
    private final Path2D.Double heatWavePath = new Path2D.Double();
    private final Ellipse2D.Double snowflakeShape = new Ellipse2D.Double();

    void drawRoad(Graphics2D g) {
        if (flightMode) drawFlightScene(g);
        else drawRoadScene(g);
        drawHud(g);
        floatingTextManager.draw(g, System.currentTimeMillis());
        long since = System.currentTimeMillis() - lastHitAt;
        if (since < 450) {
            g.setColor(new Color(255, 30, 60, (int) (120 * (1 - since / 450.0))));
            g.setStroke(STROKE_DAMAGE);
            g.drawRect(-10, -10, W + 20, H + 20);
            g.setStroke(STROKE_1F);
        }
    }

    void drawRoadScene(Graphics2D g) {
        long now = System.currentTimeMillis();
        double s = groundScroll;
        int rx0 = ROAD_X + 45, rx1 = ROAD_X + ROAD_W - 45;
        AffineTransform oldSceneTransform = null;
        if (day == HOT_DAY && energy < 50.0) {
            double delirium = (50.0 - energy) / 50.0;
            double swayX = Math.sin(now / 336.0) * 26.0 * delirium; // 420.0 / 1.25
            double swayY = Math.cos(now / 416.0) * 12.0 * delirium; // 520.0 / 1.25
            double swayAngle = Math.sin(now / 512.0) * 0.038 * delirium; // 640.0 / 1.25
            double swayScale = 1.0 + Math.sin(now / 288.0) * 0.022 * delirium; // 360.0 / 1.25

            oldSceneTransform = g.getTransform();
            g.translate(W / 2.0 + swayX, H / 2.0 + swayY);
            g.rotate(swayAngle);
            g.scale(swayScale, swayScale);
            g.translate(-W / 2.0, -H / 2.0);
        }
        g.setColor(GRASS_COLORS[day]);
        g.fillRect(-80, -80, W + 160, H + 160);
        for (int n = (int) Math.floor((s - H) / 120.0) - 1; n <= (int) Math.floor(s / 120.0) + 1; n++) {
            if ((n & 1) == 0) {
                int y = (int) (s - (n + 1) * 120.0);
                g.setColor(new Color(255, 255, 255, 14));
                g.fillRect(0, y, ROAD_X, 120);
                g.fillRect(ROAD_X + ROAD_W, y, W - ROAD_X - ROAD_W, 120);
            }
        }
        int n0 = (int) Math.floor((s - H) / 160.0) - 1, n1 = (int) Math.floor(s / 160.0) + 2;
        double fy = finishY();
        double sceneryFy = finishSceneryY();
        boolean hasSceneryFinish = sceneryFy > -9000;
        double prefinishSceneryStartY = sceneryFy + PREFINISH_SCENERY_CLEARANCE;
        for (int n = n0; n <= n1; n++) {
            double topY = s - (n + 1) * 160.0;
            // Cull before drawing, including while the finish is still just above the viewport.
            if (hasSceneryFinish && topY < prefinishSceneryStartY) continue;
            drawLot(g, 0, n, topY);
            drawLot(g, 1, n, topY);
        }
        BufferedImage roadTile = day != 1 ? ArtAssets.load("Environment", "Road_tile.png") : null;
        if (roadTile == null && day != 1) {
            roadTile = ArtAssets.load("RoadTile", "Road_tile.png");
        }
        if (roadTile != null) {
            int tileH = Math.max(64, roadTile.getHeight());
            double startTileY = (s % tileH) - tileH;
            for (double ty = startTileY; ty < H; ty += tileH) {
                g.drawImage(roadTile, ROAD_X, (int) Math.round(ty), ROAD_W, tileH, null);
            }
            for (int n = n0; n <= n1; n++) {
                double ly = s - (n + 1) * 160.0 + 100;
                drawLamp(g, ROAD_X + 9, ly, 1);
                drawLamp(g, ROAD_X + ROAD_W - 9, ly, -1);
            }
        } else {
            // vỉa hè lát gạch
            g.setColor(day == 2 ? new Color(220, 226, 232) : new Color(206, 193, 168));
            g.fillRect(ROAD_X, 0, 45, H);
            g.fillRect(rx1, 0, 45, H);
            g.setColor(new Color(0, 0, 0, 22));
            for (double y = (s % 44) - 44; y < H; y += 44) {
                g.fillRect(ROAD_X, (int) y, 45, 2);
                g.fillRect(rx1, (int) y, 45, 2);
            }
            g.fillRect(ROAD_X + 22, 0, 1, H);
            g.fillRect(rx1 + 22, 0, 1, H);
            g.setColor(new Color(150, 140, 120));
            g.fillRect(rx0 - 4, 0, 4, H);
            g.fillRect(rx1, 0, 4, H);
            g.setColor(new Color(255, 255, 255, 70));
            g.fillRect(rx0 - 6, 0, 2, H);
            g.fillRect(rx1 + 4, 0, 2, H);
            for (int n = n0; n <= n1; n++) {
                double ly = s - (n + 1) * 160.0 + 100;
                drawLamp(g, ROAD_X + 9, ly, 1);
                drawLamp(g, ROAD_X + ROAD_W - 9, ly, -1);
            }
            // Ngày 2 (day == 1) bị ngập: bỏ toàn bộ mặt đường và vạch sơn bên dưới lớp nước.
            if (day != 1) {
                g.setColor(ASPHALT_COLORS[day]);
                g.fillRect(rx0, 0, rx1 - rx0, H);
                g.setColor(new Color(0, 0, 0, 16));
                for (int l = 0; l < 3; l++) {
                    g.fillRect((int) laneX(l) - 30, 0, 14, H);
                    g.fillRect((int) laneX(l) + 16, 0, 14, H);
                }
                for (int n = n0; n <= n1; n++) {
                    int h = hash(n, 7);
                    double py = s - (n + 1) * 160.0 + (h % 120);
                    double px = rx0 + 20 + (h / 7) % (rx1 - rx0 - 90);
                    g.setColor(new Color(0, 0, 0, 26));
                    g.fill(new RoundRectangle2D.Double(px, py, 36 + h % 30, 12 + h % 10, 6, 6));
                    g.setColor(new Color(0, 0, 0, 40));
                    g.setStroke(STROKE_CRACK);
                    g.draw(new Line2D.Double(px + 60, py + 30, px + 74, py + 52));
                    g.draw(new Line2D.Double(px + 74, py + 52, px + 70, py + 70));
                    g.setStroke(STROKE_1F);
                    if (hash(n, 3) % 9 == 0) {
                        double cy = s - (n + 1) * 160.0 + 80;
                        g.setColor(new Color(245, 245, 238, 205));
                        for (int i = 0; i < 10; i++) g.fill(new Rectangle2D.Double(rx0 + 6 + i * 46, cy - 22, 26, 44));
                    }
                }
                g.setColor(new Color(240, 240, 235, 210));
                g.fillRect(rx0 + 6, 0, 3, H);
                g.fillRect(rx1 - 9, 0, 3, H);
                for (double y = (s % 80) - 80; y < H; y += 80) {
                    g.fillRect((int) dividerX(1) - 2, (int) y, 4, 40);
                    g.fillRect((int) dividerX(2) - 2, (int) y, 4, 40);
                }
            }
        }
        if (day == 1) drawFlood(g, rx0, rx1, s, now);
        // cây ven đường (tán lá che nhẹ vỉa hè)
        for (int n = n0; n <= n1; n++) {
            int h = hash(n, 11);
            double ty = s - (n + 1) * 160.0 + 30 + h % 90;
            double leftRadius = 28 + h % 8;
            double rightRadius = 28 + (h / 3) % 8;
            double rightY = ty + 60;
            if (!hasSceneryFinish || ty - leftRadius >= prefinishSceneryStartY) {
                drawTree(g, ROAD_X - 4, ty, leftRadius, h / 5);
            }
            if (!hasSceneryFinish || rightY - rightRadius >= prefinishSceneryStartY) {
                drawTree(g, ROAD_X + ROAD_W + 4, rightY, rightRadius, h / 9);
            }
        }
        // trường học + vạch đích
        if (fy > 0) {
            drawFinishApproach(g, fy, s, roadTile, rx0, rx1, now);
            SchoolBuilding.drawFinishShadow(g, 0, fy, W, this);
            drawCampus(g, fy);
        }
        // xe cộ, tia sét, người chơi
        for (Thing o : things) {
            if (o.kind == 11 || o.kind == 14 || (o instanceof Shark shark && shark.isGroundLayer())) o.draw(g, this);
        }
        for (Thing o : things) {
            if (o.kind != 11 && o.kind != 14 && !(o instanceof Shark shark && shark.isGroundLayer())) o.draw(g, this);
        }
        player.draw(g, this);
        if (shieldActive) {
            drawShieldAura(g, player.x, player.y, now);
        }
        if (day == 2 && now < frozenUntil) {
            drawFreezeEffect(g, player.x, player.y, now);
        }
        if (now < hitSlowUntil) {
            drawCollisionSlowEffect(g, player.x, player.y, now);
        }
        if (day != 1 && (curbEdgeTime > 0.15 || curbOnFire)) {
            drawVehicleFireEffect(g, player.x, player.y, curbEdgeTime, curbOnFire, now);
        } else if (day == 1 && map2CurbSlowFactor < 0.98) {
            drawBoatCurbSplash(g, player.x, player.y, (1.0 - map2CurbSlowFactor) / 0.50, now);
        }
        // On the hot day, the sunlight haze should tint the gate too.
        if (day == HOT_DAY && fy > 0) SchoolBuilding.drawFinishGateForeground(g, 0, fy, W, this);
        // thời tiết
        if (day == 1) {
            g.setColor(new Color(10, 24, 50, 30));
            g.fillRect(-80, -80, W + 160, H + 160);
            g.setColor(new Color(205, 225, 250, 150));
            g.setStroke(STROKE_RAIN);
            rainPath.reset();
            for (int i = 0; i < 110; i++) {
                double rx = (i * 137 + now * 0.12) % (W + 60) - 30;
                double ry = (i * 89 + now * 0.9) % (H + 40) - 20;
                rainPath.moveTo(rx, ry);
                rainPath.lineTo(rx - 4, ry + 16);
            }
            g.draw(rainPath);
            g.setStroke(STROKE_1F);
        } else if (day == 2) {
            g.setColor(new Color(190, 215, 245, 30));
            g.fillRect(-80, -80, W + 160, H + 160);
            boolean gustActive = windDir != 0 && now >= windWarningUntil && now < windActiveUntil;
            g.setColor(new Color(255, 255, 255, 220));
            for (int i = 0; i < 90; i++) {
                double windPush = gustActive ? windDir * (now * 0.45) : Math.sin(now / 900.0 + i) * 18;
                double fx = ((i * 97 + windPush) % W + W) % W;
                double fyy = (i * 61 + now * 0.07 * (1 + i % 3)) % (H + 20) - 10;
                double fr = 2 + (i % 3);
                snowflakeShape.setFrame(fx, fyy, fr, fr);
                g.fill(snowflakeShape);
            }
            if (gustActive) {
                // Vệt gió mùa Đông Bắc thổi tạt ngang màn hình
                g.setColor(new Color(220, 244, 255, 145));
                g.setStroke(STROKE_GUST);
                for (int i = 0; i < 28; i++) {
                    double wy = (i * 47 + now * 0.18) % H;
                    double wx = ((i * 131 + windDir * now * 0.85) % (W + 120) + (W + 120)) % (W + 120) - 60;
                    g.draw(new Line2D.Double(wx, wy, wx + windDir * 58, wy + 8));
                }
                g.setStroke(STROKE_1F);
            }
        } else if (day == HOT_DAY) {
            g.setColor(new Color(255, 214, 110, energy < 35 ? 48 : 26));
            g.fillRect(-80, -80, W + 160, H + 160);
            g.setPaint(SUN_GLARE);
            g.fillRect(0, 0, W, 250);
            g.setColor(new Color(255, 255, 255, energy < 35 ? 95 : 60));
            g.setStroke(STROKE_2F);
            int waveCount = energy < 35 ? 8 : 5;
            for (int i = 0; i < waveCount; i++) {
                heatWavePath.reset();
                double wy = 190 + i * 18;
                heatWavePath.moveTo(rx0, wy);
                double amp = energy < 35 ? 7.5 : 4.0;
                for (int x = rx0; x <= rx1; x += 20) heatWavePath.lineTo(x, wy + Math.sin(now / 210.0 + x * 0.05 + i) * amp);
                g.draw(heatWavePath);
            }
            if (energy < 35) {
                // Viền mờ choáng nắng khi Energy xuống thấp
                int pulseAlpha = 35 + (int) (35 * (0.5 + 0.5 * Math.sin(now / 140.0)));
                g.setColor(new Color(255, 95, 30, pulseAlpha));
                g.setStroke(STROKE_HEAT_PULSE);
                g.drawRect(0, 0, W, H);
            }
            g.setStroke(STROKE_1F);
        }
        // Keep the gate above vehicles on other days; hot-day light is layered over it above.
        if (day != HOT_DAY && fy > 0) SchoolBuilding.drawFinishGateForeground(g, 0, fy, W, this);
    }

    private void drawFinishApproach(Graphics2D g, double finishY, double scroll,
                                    BufferedImage roadTile, int rx0, int rx1, long now) {
        int approachHeight = (int) Math.ceil(finishY + 28);
        if (approachHeight <= 0) return;

        Graphics2D approach = (Graphics2D) g.create();
        approach.clipRect(0, 0, W, approachHeight);

        // Clear roadside lots in the finish area, then continue the road surface behind the gate.
        approach.setColor(GRASS_COLORS[day]);
        approach.fillRect(0, 0, W, approachHeight);
        if (roadTile != null) {
            int tileH = Math.max(64, roadTile.getHeight());
            double tileY = (scroll % tileH) - tileH;
            for (; tileY < approachHeight; tileY += tileH) {
                approach.drawImage(roadTile, ROAD_X, (int) Math.round(tileY), ROAD_W, tileH, null);
            }
        } else {
            approach.setColor(day == 2 ? new Color(220, 226, 232) : new Color(206, 193, 168));
            approach.fillRect(ROAD_X, 0, 45, approachHeight);
            approach.fillRect(rx1, 0, 45, approachHeight);
            approach.setColor(ASPHALT_COLORS[day]);
            approach.fillRect(rx0, 0, rx1 - rx0, approachHeight);
            approach.setColor(new Color(240, 240, 235, 210));
            approach.fillRect(rx0 + 6, 0, 3, approachHeight);
            approach.fillRect(rx1 - 9, 0, 3, approachHeight);
            for (double y = (scroll % 80) - 80; y < approachHeight; y += 80) {
                approach.fillRect((int) dividerX(1) - 2, (int) y, 4, 40);
                approach.fillRect((int) dividerX(2) - 2, (int) y, 4, 40);
            }
        }
        if (day == 1) drawFlood(approach, rx0, rx1, scroll, now);

        // Two matching, evenly spaced rows, set just outside the sidewalk edges.
        int row = 0;
        long firstTreeIndex = (long) Math.floor((scroll + 40) / 80.0);
        double rowOffset = scroll + 40 - firstTreeIndex * 80.0;
        for (double y = rowOffset; y + 40 < finishY; y += 80, row++) {
            int variant = (int) Math.floorMod(firstTreeIndex - row, 14L);
            drawTree(approach, ROAD_X - 4, y, 32, variant);
            drawTree(approach, ROAD_X + ROAD_W + 4, y, 32, variant + 4);
        }
        approach.dispose();
    }

}


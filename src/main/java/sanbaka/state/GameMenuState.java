package sanbaka.state;

import java.awt.*;
import java.util.*;
import sanbaka.model.MenuButton;
import sanbaka.model.Scene;

/** Menu, điều hướng và tiến trình mở khóa cảnh. */
public abstract class GameMenuState extends GameState {
    public static final String SECRET_HINT_DIALOG_TEXT = "Bạn có bỏ lỡ thứ gì trên đường đến trường không ?:3";
    public Font titleFont = new Font("SansSerif", Font.BOLD, 42);
    public static final boolean UNLOCK_ALL = false;     // true: mở khóa mọi cảnh và vào thẳng menu chọn cảnh để test
    public static final int SCENES = 11, HOWTO = 12, PAUSE = 13;
    public static final int SC_ROOM = 0, SC_JAM = 1, SC_AFTER = 2, SC_SECRET = 3;
    public static final int CARD_TO_DIALOG = 0, CARD_TO_ROOM = 1, CARD_TO_AIR = 2;
    public static final int FADE_ROOM = 2;
    public static final java.io.File SAVE_FILE = sanbaka.assets.AppPaths.saveFile();

    public final java.util.List<Scene> scenes = new ArrayList<>();
    public final java.util.List<MenuButton> btns = new ArrayList<>();
    public int maxScene = -1;           // cảnh xa nhất đã mở khóa
    public long sceneUnlockVersion;
    public boolean won = false;         // đã thắng game (HE) chưa
    public boolean dayFiveAfterCompleted = false;
    public int cardNext = CARD_TO_DIALOG;
    public int fadeDialogIndex = 0;
    public int mouseX = -1, mouseY = -1, menuSel = 0, backTarget = TITLE;
    public boolean menuKeyboardActive = false;
    public boolean menuForegroundOnly = false;
    public boolean clearProgressDialog = false;
    public boolean secretHintDialog = false;
    public Runnable restartGameAction;
    private int draggingVolumeSlider = -1;
    public int menuTransitionFrom = -1;
    public int menuTransitionTo = -1;
    public long menuTransitionStart = 0;
    public static final long MENU_TRANSITION_MS = 520;
    public long pauseStart = 0;
    public int pausedScreen = ROAD;

    public int indexOfMarker(String marker) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).who.equals(marker)) return i;
        }
        throw new IllegalArgumentException("Không tìm thấy " + marker);
    }

    public void buildScenes() {
        scenes.clear();
        for (int d = 1; d <= 5; d++) {
            Scene r = new Scene();
            r.dayIdx = d - 1;
            r.type = SC_ROOM;
            r.name = "Ở trọ";
            r.index = indexOfMarker("@NGÀY " + d + " · TẠI PHÒNG TRỌ");
            scenes.add(r);
            if (d == 5) {
                Scene j = new Scene();
                j.dayIdx = 4;
                j.type = SC_JAM;
                j.name = "Tắc đường";
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i).who.startsWith("@TRÊN ĐƯỜNG")) j.marker = i;
                    if (lines.get(i).text.startsWith("5 phút sau")) j.index = i;
                }
                scenes.add(j);
            }
            Scene a = new Scene();
            a.dayIdx = d - 1;
            a.type = SC_AFTER;
            a.name = "Sau khi thi";
            a.index = indexOfMarker("@NGÀY " + d + " · SAU KHI THI");
            scenes.add(a);
            if (d == 5) {
                Scene secret = new Scene();
                secret.dayIdx = 4;
                secret.type = SC_SECRET;
                secret.name = "SE???";
                secret.index = indexOfMarker("@SE · SECRET ENDING");
                scenes.add(secret);
            }
        }
    }

    public int sceneIndex(int type, int dayIdx) {
        for (int i = 0; i < scenes.size(); i++) {
            if (scenes.get(i).type == type && scenes.get(i).dayIdx == dayIdx) return i;
        }
        return -1;
    }

    public boolean sceneUnlocked(int i) {
        if (i >= 0 && i < scenes.size() && scenes.get(i).type == SC_SECRET) {
            int dayFiveAfterScene = sceneIndex(SC_AFTER, 4);
            return mysteryBoxSecured && dayFiveAfterScene >= 0
                    && maxScene >= dayFiveAfterScene && dayFiveAfterCompleted;
        }
        return UNLOCK_ALL || i <= maxScene;
    }

    public void unlockScene(int type, int dayIdx) {
        int i = sceneIndex(type, dayIdx);
        if (i > maxScene) {
            maxScene = i;
            sceneUnlockVersion++;
            saveProgress();
        }
    }

    public void loadProgress() {
        Properties p = new Properties();
        try (java.io.InputStream in = new java.io.FileInputStream(SAVE_FILE)) {
            p.load(in);
        } catch (Exception e) {
            // chưa có tiến trình đã lưu
            return;
        }

        try {
            String sceneKey = p.getProperty("maxSceneKey", "").trim();
            int loadedScene = -1;
            if (!sceneKey.isEmpty()) {
                String[] parts = sceneKey.split(":", 2);
                if (parts.length == 2) {
                    int type = Integer.parseInt(parts[0]);
                    int dayIdx = Integer.parseInt(parts[1]);
                    for (int i = 0; i < scenes.size(); i++) {
                        Scene scene = scenes.get(i);
                        if (scene.type == type && scene.dayIdx == dayIdx) {
                            loadedScene = i;
                            break;
                        }
                    }
                }
            } else {
                int legacyIndex = Integer.parseInt(p.getProperty("maxScene", "-1").trim());
                loadedScene = Math.max(-1, Math.min(scenes.size() - 1, legacyIndex));
            }
            maxScene = loadedScene;
        } catch (Exception ignored) {
            maxScene = -1;
        }
        won = Boolean.parseBoolean(p.getProperty("won", "false").trim());
        mysteryBoxSecured = Boolean.parseBoolean(p.getProperty("mysteryBoxSecured", "false").trim());
        dayFiveAfterCompleted = Boolean.parseBoolean(p.getProperty("dayFiveAfterCompleted", "false").trim());
    }

    public void saveProgress() {
        try (java.io.OutputStream out = new java.io.FileOutputStream(SAVE_FILE)) {
            Properties p = new Properties();
            p.setProperty("maxScene", String.valueOf(maxScene));
            if (maxScene >= 0 && maxScene < scenes.size()) {
                Scene scene = scenes.get(maxScene);
                p.setProperty("maxSceneKey", scene.type + ":" + scene.dayIdx);
            }
            p.setProperty("won", String.valueOf(won));
            p.setProperty("mysteryBoxSecured", String.valueOf(mysteryBoxSecured));
            p.setProperty("dayFiveAfterCompleted", String.valueOf(dayFiveAfterCompleted));
            p.store(out, "Tuan thi cua SVBK - tien trinh choi");
        } catch (Exception e) {
            // không ghi được thì bỏ qua
        }
    }

    public String sceneLabel(int i) {
        Scene s = scenes.get(i);
        return "Ngày " + (s.dayIdx + 1) + " · " + s.name;
    }

    public String playSubtitle() {
        if (won) return "Đã thắng · Chơi lại từ đầu";
        if (maxScene < 0) return "Bắt đầu cuộc hành trình";
        return "Tiếp tục: " + sceneLabel(maxScene);
    }

    /** "Vào chơi": chưa thắng thì tiếp tục từ cảnh xa nhất đã mở khóa, thắng rồi thì chơi lại từ đầu. */
    public void playPressed() {
        if (won || maxScene < 0) newGame();
        else startScene(maxScene);
    }

    public void resetRunState() {
        left = right = up = down = keyE = false;
        flightMode = false;
        roadPausedForTraffic = false;
        trafficSceneShown = false;
        airSceneShown = false;
        things.clear();
        birds.clear();
        cardNarration = false;
        cardNext = CARD_TO_DIALOG;
        stageProgressMs = 0.0;
        currentProgressFactor = 1.0;
        curbEdgeTime = 0.0;
        curbBurnFraction = 0.0;
        curbOnFire = false;
        map2CurbSlowFactor = 1.0;
        hitSlowUntil = 0;
        hitSlowFactor = 1.0;
        knockbackVy = 0.0;
        knockbackVx = 0.0;
        boss = null;
        missiles.clear();
        enemyPlanes.clear();
        enemyBombs.clear();
        bossBullets.clear();
        explosions.clear();
        lastMissileFiredAt = 0;
        flightStartedAt = 0;
        flightBossTriggered = false;
    }

    public void newGame() {
        resetRunState();
        mysteryBoxSpawned = false;
        mysteryBoxCollected = false;
        day = 0;
        dialogIndex = 0;
        screen = DIALOG;
        fadeInStart = System.currentTimeMillis();
    }

    /** Bắt đầu một cảnh: màn hình đen in tên cảnh, rồi vào cảnh. */
    public void startScene(int i) {
        Scene s = scenes.get(i);
        long now = System.currentTimeMillis();
        resetRunState();
        day = s.dayIdx;
        cardStart = now;
        cardTop = "NGÀY " + (s.dayIdx + 1);
        if (s.type == SC_ROOM) {
            dialogIndex = s.index;
            cardMain = "Ở TRỌ";
            cardNext = CARD_TO_ROOM;
        } else if (s.type == SC_AFTER) {
            dialogIndex = s.index + 1;
            cardMain = "SAU KHI THI";
        } else if (s.type == SC_SECRET) {
            dialogIndex = s.index + 1;
            cardTop = "NGÀY 5";
            cardMain = "SAU BUỔI HẸN HÒ";
        } else {
            retryDialogIndex = s.marker;
            dialogIndex = s.index;
            cardTop = "";
            cardMain = lines.get(s.index).text;
            cardNarration = true;
            roadPausedForTraffic = true;
            trafficSceneShown = true;
            roadPausedAt = now;
            stageStarted = now - ROAD_DURATION_MS / 3;
            callStartedAt = 0;
            hp = 100;
            stageProgressMs = ROAD_DURATION_MS / 3.0;
            elapsed = ROAD_DURATION_MS / 3;
            unlockScene(SC_JAM, 4);
        }
        screen = CARD;
    }

    public void pauseGame() {
        if (screen != ROAD && screen != DIALOG && screen != ROOM && screen != MARIO) return;
        pausedScreen = screen;
        pauseStart = System.currentTimeMillis();
        screen = PAUSE;
        menuSel = 0;
        menuKeyboardActive = false;
        sanbaka.assets.SoundManager.pauseBgm();
    }

    public void resumeFromPause() {
        long now = System.currentTimeMillis();
        long d = now - pauseStart;
        if (pausedScreen == ROAD) {
        stageStarted += d;
        lastSpawn += d;
        lastBolt += d;
        lastBird += d;
        if (player.invulnerable > 0) player.invulnerable += d;
        if (lastHitAt > 0) lastHitAt += d;
        if (hitSlowUntil > 0) hitSlowUntil += d;
        if (nextWindAt > 0) nextWindAt += d;
        if (windWarningUntil > 0) windWarningUntil += d;
        if (windActiveUntil > 0) windActiveUntil += d;
        if (frozenUntil > 0) frozenUntil += d;
        if (iceSlipUntil > 0) iceSlipUntil += d;
        if (lastDogSpawn > 0) lastDogSpawn += d;
        if (flightStartedAt > 0) flightStartedAt += d;
        if (lastMissileFiredAt > 0) lastMissileFiredAt += d;
        if (boss != null) {
            if (boss.stateStartedAt > 0) boss.stateStartedAt += d;
            if (boss.dialogueStartedAt > 0) boss.dialogueStartedAt += d;
            if (boss.lastDashPickTime > 0) boss.lastDashPickTime += d;
            if (boss.lastAimShootTime > 0) boss.lastAimShootTime += d;
            if (boss.laserAimStart > 0) boss.laserAimStart += d;
            if (boss.lastPlaneSpawn > 0) boss.lastPlaneSpawn += d;
            if (boss.lastBirdSpawn > 0) boss.lastBirdSpawn += d;
            if (boss.lastBombSpawn > 0) boss.lastBombSpawn += d;
            if (boss.lastSquadronSpawn > 0) boss.lastSquadronSpawn += d;
            if (boss.lastSprayShoot > 0) boss.lastSprayShoot += d;
            if (boss.lastHitAt > 0) boss.lastHitAt += d;
        }
        lastFrameAt = now;
        } else if (pausedScreen == MARIO) {
            if (marioGame != null) marioGame.resumeFromPause(now);
        } else {
            pauseDialogTyping(d);
            if (chatAnimStart > 0) chatAnimStart += d;
            if (callStartedAt > 0) callStartedAt += d;
        }
        screen = pausedScreen;
        sanbaka.assets.SoundManager.resumeBgm();
        requestFocusInWindow();
    }

    public void handleEscape() {
        if (screen == SCENES && secretHintDialog) {
            secretHintDialog = false;
            returnFromMenuPage();
            return;
        }
        if (screen == HOWTO && clearProgressDialog) {
            clearProgressDialog = false;
            return;
        }
        if (screen == ROAD || screen == DIALOG || screen == ROOM || screen == MARIO) pauseGame();
        else if (screen == PAUSE) resumeFromPause();
        else if (screen == SCENES || screen == HOWTO || screen == INTRO) {
            returnFromMenuPage();
        }
    }

    public void activate(String id) {
        if (menuTransitionTo >= 0) return;
        if (id.startsWith("scene:")) {
            startScene(Integer.parseInt(id.substring(6)));
            return;
        }
        switch (id) {
            case "play": playPressed(); break;
            case "scenes": openMenuPage(SCENES); break;
            case "chars": openMenuPage(INTRO); break;
            case "howto": openMenuPage(HOWTO); break;
            case "secret_info":
                secretHintDialog = true;
                typedDialogIndex = dialogIndex;
                typedDialogStartedAt = System.currentTimeMillis();
                lastBeepCharCount = 0;
                break;
            case "back": returnFromMenuPage(); break;
            case "pause": pauseGame(); break;
            case "resume": resumeFromPause(); break;
            case "main": screen = TITLE; menuSel = 0; dialogIndex = 0; break;
            default: break;
        }
    }

    public void openMenuPage(int target) {
        backTarget = screen;
        menuSel = 0;
        menuKeyboardActive = false;
        if (screen == TITLE) {
            menuTransitionFrom = TITLE;
            menuTransitionTo = target;
            menuTransitionStart = System.currentTimeMillis();
        } else {
            screen = target;
        }
    }

    public void returnFromMenuPage() {
        menuSel = 0;
        menuKeyboardActive = false;
        if (backTarget == TITLE && (screen == SCENES || screen == INTRO || screen == HOWTO)) {
            menuTransitionFrom = screen;
            menuTransitionTo = TITLE;
            menuTransitionStart = System.currentTimeMillis();
        } else {
            screen = backTarget;
        }
    }

    public void activateMenuSel() {
        String[] ids = screen == PAUSE
                ? new String[]{"resume", "scenes", "howto", "main"}
                : new String[]{"play", "scenes", "chars", "howto"};
        activate(ids[Math.max(0, Math.min(ids.length - 1, menuSel))]);
    }

    public void activateHoveredMenuButton() {
        for (int i = btns.size() - 1; i >= 0; i--) {
            MenuButton b = btns.get(i);
            if (b.menuIndex >= 0 && mouseX >= b.x && mouseX <= b.x + b.w
                    && mouseY >= b.y && mouseY <= b.y + b.h) {
                activate(b.id);
                return;
            }
        }
    }

    public void handleClick(int x, int y) {
        if (menuTransitionTo >= 0) return;
        if (screen == SCENES && secretHintDialog) {
            if (x >= 20 && x <= 66 && y >= 16 && y <= 62) {
                secretHintDialog = false;
                returnFromMenuPage();
            }
            return;
        }
        if (screen == HOWTO && clearProgressDialog) {
            if (x >= 340 && x <= 470 && y >= 350 && y <= 398) {
                clearProgressDialog = false;
                maxScene = -1;
                won = false;
                mysteryBoxSecured = false;
                dayFiveAfterCompleted = false;
                mysteryBoxCollected = false;
                sceneUnlockVersion++;
                try { java.nio.file.Files.deleteIfExists(SAVE_FILE.toPath()); } catch (Exception ignored) {}
                if (restartGameAction != null) restartGameAction.run();
            } else if (x >= 490 && x <= 620 && y >= 350 && y <= 398) {
                clearProgressDialog = false;
            }
            return;
        }
        if (screen == HOWTO && x >= 340 && x <= 800 && y >= 130 && y <= 160) {
            setSettingsVolumeFromSlider(0, x);
            return;
        }
        if (screen == HOWTO && x >= 340 && x <= 800 && y >= 182 && y <= 212) {
            setSettingsVolumeFromSlider(1, x);
            return;
        }
        if (screen == HOWTO && x >= 330 && x <= 630 && y >= 230 && y <= 270) {
            clearProgressDialog = true;
            return;
        }
        for (int i = btns.size() - 1; i >= 0; i--) {
            MenuButton b = btns.get(i);
            if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) {
                activate(b.id);
                return;
            }
        }
    }

    public void onMouse(int x, int y) {
        mouseX = x;
        mouseY = y;
        if (screen == SCENES && secretHintDialog) {
            boolean over = x >= 20 && x <= 66 && y >= 16 && y <= 62;
            setCursor(Cursor.getPredefinedCursor(over ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            return;
        }
        if (screen == HOWTO && clearProgressDialog) {
            boolean overConfirmButton = x >= 340 && x <= 470 && y >= 350 && y <= 398
                    || x >= 490 && x <= 620 && y >= 350 && y <= 398;
            setCursor(Cursor.getPredefinedCursor(overConfirmButton ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            return;
        }
        if (draggingVolumeSlider >= 0 && screen == HOWTO) {
            setSettingsVolumeFromSlider(draggingVolumeSlider, x);
        }
        menuKeyboardActive = false;
        boolean over = screen == HOWTO && x >= 330 && x <= 630 && y >= 230 && y <= 270;
        for (MenuButton b : btns) {
            if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) {
                over = true;
                if (b.menuIndex >= 0) menuSel = b.menuIndex;
            }
        }
        setCursor(Cursor.getPredefinedCursor(over ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    public void beginSettingsSliderDrag(int x, int y) {
        if (screen != HOWTO || clearProgressDialog) return;
        if (y >= 130 && y <= 160 && x >= 340 && x <= 800) draggingVolumeSlider = 0;
        else if (y >= 182 && y <= 212 && x >= 340 && x <= 800) draggingVolumeSlider = 1;
        if (draggingVolumeSlider >= 0) setSettingsVolumeFromSlider(draggingVolumeSlider, x);
    }

    public void endSettingsSliderDrag() {
        draggingVolumeSlider = -1;
    }

    private void setSettingsVolumeFromSlider(int slider, int x) {
        float value = Math.max(0f, Math.min(1f, (x - 360) / 420f));
        if (slider == 0) sanbaka.assets.SoundManager.setMusicVolume(value);
        else sanbaka.assets.SoundManager.setEffectsVolume(value);
    }

    // ---------- vẽ nút bấm ----------
    public MenuButton addBtn(String id, double x, double y, double w, double h, int menuIndex) {
        MenuButton b = new MenuButton(id, x, y, w, h, menuIndex);
        btns.add(b);
        return b;
    }

    public boolean isHover(double x, double y, double w, double h) {
        return !menuForegroundOnly && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }
}




package com.yllite.app;

import android.graphics.Rect;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 团购福袋面板的自绘标题、操作按钮和观看任务状态。 */
final class GroupBuyPanel {
    static final String ENTRY = "生活服务-直播-福袋";

    enum Stage { UNKNOWN, COMMENT, START_WATCH, WATCHING, SHARE, PARTICIPATED }

    final Stage status;
    final long drawSeconds;
    final boolean requiresShare;
    final boolean shareAchieved;
    private final Map<Stage, Rect> buttons;

    private GroupBuyPanel(Stage status, Map<Stage, Rect> buttons, long drawSeconds,
                          boolean requiresShare, boolean shareAchieved) {
        this.status = status;
        this.buttons = buttons;
        this.drawSeconds = drawSeconds;
        this.requiresShare = requiresShare;
        this.shareAchieved = shareAchieved;
    }

    Stage nextAction(Set<Stage> attempted, boolean canShare) {
        if (status == Stage.PARTICIPATED) return Stage.UNKNOWN;
        Stage next = Stage.UNKNOWN;
        Rect nextBounds = null;
        for (Map.Entry<Stage, Rect> entry : buttons.entrySet()) {
            Stage action = entry.getKey();
            if (attempted.contains(action)
                    || (action == Stage.SHARE && (!canShare || shareAchieved))
                    || (action == Stage.START_WATCH && status == Stage.WATCHING)) continue;
            Rect bounds = entry.getValue();
            if (nextBounds == null || bounds.centerY() < nextBounds.centerY()
                    || (bounds.centerY() == nextBounds.centerY() && bounds.centerX() < nextBounds.centerX())) {
                next = action;
                nextBounds = bounds;
            }
        }
        return next;
    }

    Rect buttonFor(Stage action) { return buttons.get(action); }

    static GroupBuyPanel read(List<OcrHelper.Item> items, int width, int height) {
        boolean hasTitle = false;
        Stage status = Stage.UNKNOWN;
        Map<Stage, Rect> buttons = new EnumMap<>(Stage.class);
        long drawSeconds = -1;
        int shareRowY = -1;
        for (OcrHelper.Item item : items) {
            Rect box = item.box;
            if (box == null || box.isEmpty() || item.text == null) continue;
            String text = compact(item.text);
            float y = (float) box.centerY() / height;
            if (y >= .75f && y <= .88f && box.centerX() < width * .26f && text.equals("分享直播间")) {
                shareRowY = box.centerY();
            }
            if (box.centerX() < width * 0.30f || box.centerX() > width * 0.70f) continue;
            if (y >= 0.44f && y <= 0.73f) {
                if (text.equals("团购福袋")) hasTitle = true;
                if (text.endsWith("后开奖")) drawSeconds = Math.max(drawSeconds, BotCore.parseCountdownSeconds(text));
            }
            if (y < 0.78f || y > 0.97f || box.height() > height * 0.045f) continue;
            if (text.equals("发送评论") || text.equals("发送评论参与抽奖")) buttons.putIfAbsent(Stage.COMMENT, box);
            if (text.equals("开始观看直播任务参与抽奖")) buttons.putIfAbsent(Stage.START_WATCH, box);
            if (text.startsWith("还需观看直播") && status == Stage.UNKNOWN) status = Stage.WATCHING;
            if (text.equals("分享直播间") || text.equals("分享直播间参与抽奖")) buttons.putIfAbsent(Stage.SHARE, box);
            if (text.equals("已参与") || text.equals("已参与抽奖") || text.equals("参与成功")
                    || text.equals("参与成功等待开奖") || text.equals("已成功参与")
                    || text.equals("任务已完成等待开奖")) status = Stage.PARTICIPATED;
        }
        if (!hasTitle) return null;
        boolean shareAchieved = false;
        if (shareRowY >= 0) {
            for (OcrHelper.Item item : items) {
                Rect box = item.box;
                if (box != null && item.text != null && box.centerX() > width * .75f
                        && Math.abs(box.centerY() - shareRowY) < height * .013f && compact(item.text).equals("已达成")) {
                    shareAchieved = true;
                    break;
                }
            }
        }
        return new GroupBuyPanel(status, buttons, drawSeconds,
                shareRowY >= 0 || buttons.containsKey(Stage.SHARE), shareAchieved);
    }

    private static String compact(String text) {
        return text.replaceAll("[\\s　]+", "").replace('：', ':');
    }
}

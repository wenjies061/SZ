package com.yllite.app;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

/** 团购福袋任务打开的抖音私信分享面板。 */
final class DouyinShareSheet {
    private static final String SELECTED = "已选中,";

    private enum Layout {
        LEGACY("mbl", "v6m", "b_1", "sey", "l-c", "swc", null),
        AVATAR_CHECKMARK("l-q", "v6i", "b=y", "sev", "l9h", "srv", "lay");

        final String header;
        final String row;
        final String card;
        final String label;
        final String send;
        final String draft;
        final String checkmark;

        Layout(String header, String row, String card, String label, String send, String draft, String checkmark) {
            this.header = header;
            this.row = row;
            this.card = card;
            this.label = label;
            this.send = send;
            this.draft = draft;
            this.checkmark = checkmark;
        }
    }

    private final AccessibilityNodeInfo recipient;
    private final AccessibilityNodeInfo send;
    private final int matches;
    private final int selectedCount;
    private final boolean recipientSelected;
    private final boolean emptyDraft;

    private DouyinShareSheet(AccessibilityNodeInfo recipient, AccessibilityNodeInfo send, int matches,
                            int selectedCount, boolean recipientSelected, boolean emptyDraft) {
        this.recipient = recipient;
        this.send = send;
        this.matches = matches;
        this.selectedCount = selectedCount;
        this.recipientSelected = recipientSelected;
        this.emptyDraft = emptyDraft;
    }

    static DouyinShareSheet read(AccessibilityNodeInfo root, String pkg, String name) {
        String id = pkg + ":id/";
        for (Layout layout : Layout.values()) {
            AccessibilityNodeInfo header = uniqueVisible(root, id + layout.header);
            if (header == null || !textOf(header).equals("分享给")) continue;
            AccessibilityNodeInfo row = uniqueVisible(root, id + layout.row);
            if (row != null) return readRecipients(root, row, id, layout, name);
        }
        return null;
    }

    private static DouyinShareSheet readRecipients(AccessibilityNodeInfo root, AccessibilityNodeInfo row,
                                                   String id, Layout layout, String name) {
        AccessibilityNodeInfo recipient = null;
        int matches = 0;
        int selected = 0;
        boolean recipientSelected = false;
        for (AccessibilityNodeInfo card : row.findAccessibilityNodeInfosByViewId(id + layout.card)) {
            CharSequence desc = card.getContentDescription();
            String state = desc == null ? "" : desc.toString().trim();
            boolean announced = state.startsWith(SELECTED) || state.startsWith("已选中，");
            AccessibilityNodeInfo checkmark = layout.checkmark == null ? null : uniqueVisible(card, id + layout.checkmark);
            if (announced || checkmark != null) selected++;
            String cardName = announced ? state.substring(SELECTED.length()) : state.replaceFirst("[,，]$", "");
            AccessibilityNodeInfo label = uniqueVisible(card, id + layout.label);
            if (card.isVisibleToUser() && card.isEnabled() && label != null
                    && name.equals(normalizeRecipient(textOf(label)))
                    && name.equals(normalizeRecipient(cardName))) {
                matches++;
                recipient = uniqueVisible(card, id + "amd");
                recipientSelected = announced || checkmark != null;
            }
        }
        AccessibilityNodeInfo send = uniqueVisible(root, id + layout.send);
        AccessibilityNodeInfo draft = uniqueVisible(root, id + layout.draft);
        boolean emptyDraft = draft != null && !draft.isFocused()
                && (textOf(draft).isEmpty() || textOf(draft).equals("分享此刻的想法"));
        return new DouyinShareSheet(recipient, send, matches, selected, recipientSelected, emptyDraft);
    }

    static boolean isSendAction(String viewId) {
        if (viewId == null) return false;
        for (Layout layout : Layout.values()) {
            if (viewId.endsWith(":id/" + layout.send)) return true;
        }
        return false;
    }

    boolean hasUniqueRecipient() { return matches == 1; }

    boolean hasSelection() { return selectedCount != 0 || send != null; }

    AccessibilityNodeInfo selectionAvatar() {
        if (!hasUniqueRecipient() || hasSelection() || recipient == null || !recipient.refresh()
                || !recipient.isVisibleToUser() || !recipient.isEnabled() || !recipient.isClickable()) return null;
        return boundsOf(recipient) != null ? recipient : null;
    }

    AccessibilityNodeInfo verifiedSend() {
        if (!hasUniqueRecipient() || selectedCount != 1 || !recipientSelected || !emptyDraft
                || send == null || !send.refresh() || !send.isVisibleToUser() || !send.isEnabled()
                || !send.isClickable() || !textOf(send).equals("发送")) return null;
        return boundsOf(send) != null ? send : null;
    }

    private static AccessibilityNodeInfo uniqueVisible(AccessibilityNodeInfo root, String id) {
        AccessibilityNodeInfo found = null;
        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(id)) {
            if (!node.isVisibleToUser() || boundsOf(node) == null) continue;
            if (found != null) return null;
            found = node;
        }
        return found;
    }

    private static Rect boundsOf(AccessibilityNodeInfo node) {
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        return bounds.isEmpty() ? null : bounds;
    }

    private static String textOf(AccessibilityNodeInfo node) {
        CharSequence text = node.getText();
        return text == null ? "" : text.toString().trim();
    }

    static String normalizeRecipient(String text) {
        String value = text == null ? "" : text.trim();
        int end = value.length();
        while (end > 0) {
            int suffix = value.codePointBefore(end);
            if (Character.getType(suffix) != Character.PRIVATE_USE) break;
            end -= Character.charCount(suffix);
        }
        return value.substring(0, end).trim();
    }
}

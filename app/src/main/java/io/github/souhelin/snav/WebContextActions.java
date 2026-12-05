package io.github.souhelin.snav;

import android.net.Uri;
import java.util.ArrayList;
import java.util.List;
import org.mozilla.geckoview.GeckoSession;

/** Models exactly the native hit-test data, not DOM guesses or a JavaScript bridge. */
final class WebContextActions {
    enum Kind { OPEN_LINK, OPEN_PRIVATE, COPY_LINK, SHARE_LINK, VIEW_IMAGE, DOWNLOAD_IMAGE, COPY_IMAGE, SHARE_IMAGE, COPY_TEXT, SHARE_TEXT }
    static final class Action {
        final Kind kind;
        final String label, value;
        Action(Kind kind, String label, String value) { this.kind = kind; this.label = label; this.value = value; }
    }
    static boolean secure(String value) {
        if (value == null || value.length() > 65536) return false;
        Uri uri = Uri.parse(value);
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && !uri.getHost().isEmpty()
            && uri.getUserInfo() == null && !value.matches(".*[\\p{Cntrl}].*");
    }
    static List<Action> forElement(GeckoSession.ContentDelegate.ContextElement element) {
        List<Action> actions = new ArrayList<>();
        if (element == null) return actions;
        if (secure(element.linkUri)) {
            actions.add(new Action(Kind.OPEN_LINK, "Abrir link em nova aba", element.linkUri));
            actions.add(new Action(Kind.OPEN_PRIVATE, "Abrir link em aba privada", element.linkUri));
            actions.add(new Action(Kind.COPY_LINK, "Copiar endereço do link", element.linkUri));
            actions.add(new Action(Kind.SHARE_LINK, "Compartilhar link", element.linkUri));
        }
        if (element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE && secure(element.srcUri)) {
            actions.add(new Action(Kind.VIEW_IMAGE, "Visualizar imagem", element.srcUri));
            actions.add(new Action(Kind.DOWNLOAD_IMAGE, "Baixar imagem", element.srcUri));
            actions.add(new Action(Kind.COPY_IMAGE, "Copiar imagem", element.srcUri));
            actions.add(new Action(Kind.SHARE_IMAGE, "Compartilhar imagem", element.srcUri));
        }
        // This is actual link text supplied by Gecko, never alt/title presented as a selection.
        if (element.linkText != null && !element.linkText.trim().isEmpty()) {
            actions.add(new Action(Kind.COPY_TEXT, "Copiar texto do link", element.linkText));
            actions.add(new Action(Kind.SHARE_TEXT, "Compartilhar texto do link", element.linkText));
        }
        return actions;
    }
}

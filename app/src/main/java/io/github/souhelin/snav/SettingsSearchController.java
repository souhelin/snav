package io.github.souhelin.snav;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.LinearLayout;
import androidx.appcompat.view.ContextThemeWrapper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.search.SearchBar;
import com.google.android.material.search.SearchView;
import com.google.android.material.textview.MaterialTextView;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** Searches existing settings labels in memory; never toggles a setting or submits a web query. */
final class SettingsSearchController {
    static final class Entry {
        final String title, section, keywords;
        final Runnable open;
        Entry(String title, String section, String keywords, Runnable open) {
            this.title = title; this.section = section; this.keywords = keywords; this.open = open;
        }
    }
    private final Activity activity;
    private final SearchView search;
    private final LinearLayout results;
    private final Supplier<List<Entry>> entries;

    SettingsSearchController(Activity activity, SearchBar bar, SearchView search,
            LinearLayout results, Supplier<List<Entry>> entries) {
        this.activity = activity; this.search = search; this.results = results; this.entries = entries;
        search.setupWithSearchBar(bar);
        // Material 1.13 setVisible(false) hides only the internal root, not its
        // animated scrim. Hide the whole overlay when idle so no dim layer remains.
        search.setVisibility(android.view.View.INVISIBLE);
        bar.setOnClickListener(v -> {
            search.setVisibility(android.view.View.VISIBLE);
            // Settings is a destination, not a modal sheet: use the public instant
            // transition so closing during the bottom-bar morph cannot leave a scrim.
            search.setVisible(true);
            search.requestFocusAndShowKeyboard();
        });
        search.getToolbar().setNavigationOnClickListener(v -> close());
        // Search suggestions must not leak settings terms to a keyboard's personalized learning.
        search.getEditText().setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        search.getEditText().setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.getEditText().setMaxLines(1);
        search.getEditText().setSaveEnabled(false);
        search.setSaveEnabled(false);
        bar.setSaveEnabled(false);
        search.getEditText().addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { render(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });
        search.getEditText().setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            search.clearFocusAndHideKeyboard();
            render(search.getEditText().getText().toString());
            return true;
        });
        search.addTransitionListener((view, oldState, newState) -> {
            if (newState == SearchView.TransitionState.SHOWING || newState == SearchView.TransitionState.SHOWN) {
                search.setVisibility(android.view.View.VISIBLE);
                render(search.getEditText().getText().toString());
            } else if (newState == SearchView.TransitionState.HIDDEN) {
                search.setVisibility(android.view.View.INVISIBLE);
            }
        });
        render("");
    }

    static String normalize(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    static List<Entry> matching(List<Entry> entries, String query) {
        List<Entry> found = new ArrayList<>();
        String normalized = normalize(query);
        if (normalized.isEmpty()) return found;
        String[] terms = normalized.split("\\s+");
        for (Entry entry : entries) {
            String text = normalize(entry.title + " " + entry.section + " " + entry.keywords);
            boolean matches = true;
            for (String term : terms) if (!text.contains(term)) { matches = false; break; }
            if (matches) found.add(entry);
        }
        return found;
    }

    private void render(String query) {
        results.removeAllViews();
        // Closing/destroying a search must not traverse a detached Activity layout.
        List<Entry> matches = normalize(query).isEmpty() || activity.isFinishing() || activity.isDestroyed()
            ? java.util.Collections.emptyList() : matching(entries.get(), query);
        MaterialTextView status = new MaterialTextView(activity);
        status.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
        status.setPadding(0, 0, 0, Math.round(12 * activity.getResources().getDisplayMetrics().density));
        status.setText(normalize(query).isEmpty() ? "Digite para encontrar uma configuração"
            : matches.isEmpty() ? "Nenhuma configuração encontrada" : matches.size() + " resultado(s)");
        results.addView(status);
        androidx.core.view.ViewCompat.setAccessibilityLiveRegion(status, android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        for (Entry entry : matches) {
            MaterialButton row = new MaterialButton(new ContextThemeWrapper(activity, R.style.SnavTextButtonTheme));
            row.setText(entry.title + "\n" + entry.section);
            row.setTag(entry.title);
            row.setSingleLine(false);
            row.setMaxLines(4);
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setMinHeight(Math.round(64 * activity.getResources().getDisplayMetrics().density));
            row.setOnClickListener(v -> {
                close();
                entry.open.run();
            });
            results.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    boolean handleBack() {
        if (!search.isShowing()) return false;
        close();
        return true;
    }

    void close() {
        // Do not hide a page/form keyboard when this unrelated search was never open.
        if (search.isShowing() || search.getEditText().hasFocus()) search.clearFocusAndHideKeyboard();
        search.setVisible(false);
        search.setVisibility(android.view.View.INVISIBLE);
        if (search.getText().length() > 0) search.setText("");
    }
}

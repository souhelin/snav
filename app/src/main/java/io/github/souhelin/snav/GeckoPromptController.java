package io.github.souhelin.snav;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.radiobutton.MaterialRadioButton;
import com.google.android.material.textview.MaterialTextView;
import com.google.android.material.divider.MaterialDivider;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSession.PromptDelegate;
import java.util.ArrayList;
import java.util.function.Supplier;
import java.util.function.BooleanSupplier;

/** GeckoView has no default prompt UI. The embedder must complete every request. */
final class GeckoPromptController implements PromptDelegate {
    private static final int REQUEST_SITE_FILE = 4110;
    private final Activity activity;
    private GeckoSession session;
    private final java.util.Set<GeckoSession> attachedSessions =
        java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private final Supplier<String> currentUri;
    private final BooleanSupplier canShowPrompts;
    private Pending pending;
    private final GeckoFilePicker filePicker;

    private static final class Pending {
        BasePrompt prompt;
        final GeckoResult<PromptResponse> result = new GeckoResult<>();
        AlertDialog dialog;
        Pending(BasePrompt prompt) { this.prompt = prompt; }
    }

    GeckoPromptController(Activity activity, GeckoSession session, Supplier<String> currentUri, BooleanSupplier canShowPrompts) {
        this(activity, session, currentUri, canShowPrompts, REQUEST_SITE_FILE, 4112);
    }

    GeckoPromptController(Activity activity, GeckoSession session, Supplier<String> currentUri,
            BooleanSupplier canShowPrompts, int fileRequestCode, int cameraPermissionCode) {
        this.activity = activity;
        this.filePicker = new GeckoFilePicker(activity, fileRequestCode, cameraPermissionCode);
        this.session = session;
        this.currentUri = currentUri;
        this.canShowPrompts = canShowPrompts;
        attachSession(session);
    }

    void attachSession(GeckoSession target) {
        if (target == null) return;
        attachedSessions.add(target);
        target.setPromptDelegate(this);
    }

    void setActiveSession(GeckoSession target) {
        if (target == null) return;
        if (this.session != target) {
            cancelPending();
            this.session = target;
        }
        attachSession(target);
    }

    void detachSession(GeckoSession target) {
        if (target == null) return;
        if (this.session == target) {
            cancelPending();
        }
        attachedSessions.remove(target);
        target.setPromptDelegate(null);
    }

    private boolean canPresentFor(GeckoSession source) {
        return source != null && source == session && !activity.isFinishing() && !activity.isDestroyed()
            && canShowPrompts.getAsBoolean();
    }

    private Pending begin(BasePrompt prompt) {
        cancelPending();
        Pending request = new Pending(prompt);
        pending = request;
        prompt.setDelegate(new PromptInstanceDelegate() {
            @Override public void onPromptDismiss(BasePrompt dismissed) {
                if (pending == request && dismissed == request.prompt) finish(request, request.prompt::dismiss);
            }
            @Override public void onPromptUpdate(BasePrompt updated) {
                if (pending != request || !(request.prompt instanceof ChoicePrompt) || !(updated instanceof ChoicePrompt)) return;
                request.prompt.setDelegate(null);
                request.prompt = updated;
                updated.setDelegate(this);
                if (canPresentFor(session)) showChoices(request, (ChoicePrompt) updated);
                else finish(request, updated::dismiss);
            }
        });
        return request;
    }

    private void finish(Pending request, Supplier<PromptResponse> response) {
        if (pending != request) return;
        pending = null;
        request.prompt.setDelegate(null);
        PromptResponse resolved;
        try {
            resolved = request.prompt.isComplete() ? null : response.get();
        } catch (RuntimeException error) {
            resolved = request.prompt.isComplete() ? null : request.prompt.dismiss();
        }
        request.result.complete(resolved);
        if (request.dialog != null) request.dialog.dismiss();
    }

    void cancelPending() {
        if (pending != null) finish(pending, pending.prompt::dismiss);
    }

    private GeckoResult<PromptResponse> show(Pending request, MaterialAlertDialogBuilder builder) {
        // Updating a choice prompt replaces only its UI, not its original GeckoResult.
        if (request.dialog != null) {
            request.dialog.setOnCancelListener(null);
            request.dialog.setOnDismissListener(null);
            request.dialog.dismiss();
        }
        builder.setOnCancelListener(cancelled -> {
            if (request.dialog == cancelled) finish(request, request.prompt::dismiss);
        });
        AlertDialog dialog = builder.create();
        request.dialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (pending == request && request.dialog == dialog) finish(request, request.prompt::dismiss);
        });
        try { dialog.show(); }
        catch (android.view.WindowManager.BadTokenException error) { finish(request, request.prompt::dismiss); }
        return request.result;
    }

    // Do not let page-controlled titles impersonate Android's permission dialogs.
    private MaterialAlertDialogBuilder builder(String message) {
        String uri = currentUri.get();
        String host = uri == null ? null : Uri.parse(uri).getHost();
        return SnavSnackbar.dialogBuilder(activity)
            .setTitle(uri != null && "moz-extension".equalsIgnoreCase(Uri.parse(uri).getScheme())
                ? "Mensagem da extensão" : host == null ? "Mensagem do site" : "Site: " + host)
            .setMessage(message);
    }

    @Override public GeckoResult<PromptResponse> onAlertPrompt(GeckoSession session, AlertPrompt prompt) {
        if (!canPresentFor(session)) return GeckoResult.fromValue(prompt.dismiss());
        Pending request = begin(prompt);
        return show(request, builder(prompt.message).setPositiveButton("OK",
            (dialog, which) -> finish(request, prompt::dismiss)));
    }

    @Override public GeckoResult<PromptResponse> onButtonPrompt(GeckoSession session, ButtonPrompt prompt) {
        if (!canPresentFor(session)) return GeckoResult.fromValue(prompt.dismiss());
        Pending request = begin(prompt);
        return show(request, builder(prompt.message)
            .setPositiveButton("OK", (dialog, which) -> finish(request, () -> prompt.confirm(ButtonPrompt.Type.POSITIVE)))
            .setNegativeButton("Cancelar", (dialog, which) -> finish(request, () -> prompt.confirm(ButtonPrompt.Type.NEGATIVE))));
    }

    @Override public GeckoResult<PromptResponse> onTextPrompt(GeckoSession session, TextPrompt prompt) {
        if (!canPresentFor(session)) return GeckoResult.fromValue(prompt.dismiss());
        Pending request = begin(prompt);
        EditText input = new EditText(activity);
        input.setText(prompt.defaultValue);
        input.setSelectAllOnFocus(true);
        return show(request, builder(prompt.message).setView(input)
            .setPositiveButton("OK", (dialog, which) -> finish(request, () -> prompt.confirm(input.getText().toString())))
            .setNegativeButton("Cancelar", (dialog, which) -> finish(request, prompt::dismiss)));
    }

    @Override public GeckoResult<PromptResponse> onChoicePrompt(GeckoSession source, ChoicePrompt prompt) {
        if (!canPresentFor(source) || !supportedChoiceType(prompt.type))
            return GeckoResult.fromValue(prompt.dismiss());
        Pending request = begin(prompt);
        showChoices(request, prompt);
        return request.result;
    }

    private static boolean supportedChoiceType(int type) {
        return type == ChoicePrompt.Type.MENU || type == ChoicePrompt.Type.SINGLE || type == ChoicePrompt.Type.MULTIPLE;
    }

    // Unlike the external file picker, a choice surface should not survive leaving the Activity.
    void cancelChoicePrompt() {
        if (pending != null && pending.prompt instanceof ChoicePrompt) cancelPending();
    }

    private void showChoices(Pending request, ChoicePrompt prompt) {
        if (!supportedChoiceType(prompt.type)) { finish(request, prompt::dismiss); return; }
        ChoiceUi ui = new ChoiceUi(request, prompt);
        MaterialAlertDialogBuilder surface = builder(prompt.message).setView(ui.list)
            .setNegativeButton("Cancelar", (dialog, which) -> {
                if (request.prompt == prompt) finish(request, prompt::dismiss);
            });
        if (prompt.type == ChoicePrompt.Type.MULTIPLE) {
            surface.setPositiveButton("Confirmar", (dialog, which) -> ui.confirmMultiple());
        } else if (prompt.type == ChoicePrompt.Type.MENU) {
            surface.setNeutralButton("Voltar", null);
        }
        show(request, surface);
        if (pending == request && request.dialog.isShowing() && prompt.type == ChoicePrompt.Type.MENU) {
            request.dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> ui.back());
            ui.updateBackButton();
        }
    }

    private static final class ChoiceRow {
        final ChoicePrompt.Choice choice;
        final boolean disabled;
        final int depth;
        ChoiceRow(ChoicePrompt.Choice choice, boolean inheritedDisabled, int depth) {
            this.choice = choice;
            this.disabled = inheritedDisabled || choice.disabled;
            this.depth = depth;
        }
    }

    /** Virtualized list: no WebView, remote icons, HTML rendering or new engine configuration. */
    private final class ChoiceUi {
        final Pending request;
        final ChoicePrompt prompt;
        final ListView list;
        final ArrayList<ChoiceRow> rows = new ArrayList<>();
        final java.util.LinkedHashSet<String> selected = new java.util.LinkedHashSet<>();
        final java.util.ArrayDeque<ChoicePrompt.Choice[]> menus = new java.util.ArrayDeque<>();
        final BaseAdapter adapter;

        ChoiceUi(Pending request, ChoicePrompt prompt) {
            this.request = request;
            this.prompt = prompt;
            list = new ListView(activity);
            list.setTag("snav_choice_list");
            list.setDivider(null);
            list.setItemsCanFocus(false);
            if (prompt.type == ChoicePrompt.Type.MENU) {
                menus.push(prompt.choices);
                for (ChoicePrompt.Choice choice : prompt.choices) rows.add(new ChoiceRow(choice, false, 0));
            } else {
                // Iterative traversal keeps optgroups, including inherited disabled state, without recursion.
                java.util.ArrayDeque<ChoiceRow> todo = new java.util.ArrayDeque<>();
                for (int i = prompt.choices.length - 1; i >= 0; i--) todo.push(new ChoiceRow(prompt.choices[i], false, 0));
                while (!todo.isEmpty()) {
                    ChoiceRow row = todo.pop();
                    rows.add(row);
                    if (row.choice.items != null) {
                        for (int i = row.choice.items.length - 1; i >= 0; i--)
                            todo.push(new ChoiceRow(row.choice.items[i], row.disabled, row.depth + 1));
                    } else if (!row.choice.separator && row.choice.selected) selected.add(row.choice.id);
                }
            }
            adapter = new BaseAdapter() {
                @Override public int getCount() { return rows.size(); }
                @Override public ChoiceRow getItem(int position) { return rows.get(position); }
                @Override public long getItemId(int position) { return position; }
                @Override public boolean areAllItemsEnabled() { return false; }
                @Override public boolean isEnabled(int position) { return selectable(rows.get(position)); }
                @Override public int getViewTypeCount() { return 5; }
                @Override public int getItemViewType(int position) {
                    ChoicePrompt.Choice choice = rows.get(position).choice;
                    if (choice.separator) return 0;
                    if (prompt.type == ChoicePrompt.Type.MENU) return 1;
                    if (choice.items != null) return 2;
                    return prompt.type == ChoicePrompt.Type.SINGLE ? 3 : 4;
                }
                @Override public View getView(int position, View recycled, ViewGroup parent) {
                    return rowView(rows.get(position), recycled);
                }
            };
            list.setAdapter(adapter);
            list.setOnItemClickListener((parent, view, position, id) -> {
                if (!current() || !selectable(rows.get(position))) return;
                ChoiceRow row = rows.get(position);
                if (prompt.type == ChoicePrompt.Type.MENU && row.choice.items != null) {
                    menus.push(row.choice.items);
                    displayMenu();
                } else if (prompt.type == ChoicePrompt.Type.MULTIPLE) {
                    if (!selected.remove(row.choice.id)) selected.add(row.choice.id);
                    adapter.notifyDataSetChanged();
                } else finish(request, () -> prompt.confirm(row.choice));
            });
        }

        boolean current() { return pending == request && request.prompt == prompt; }

        boolean selectable(ChoiceRow row) {
            return !row.disabled && !row.choice.separator
                && (prompt.type == ChoicePrompt.Type.MENU || row.choice.items == null);
        }

        void confirmMultiple() {
            if (!current()) return;
            ArrayList<String> ids = new ArrayList<>();
            for (ChoiceRow row : rows) {
                // Keep disabled options that were already selected; never return group/separator IDs.
                if (row.choice.items == null && !row.choice.separator && selected.contains(row.choice.id)) ids.add(row.choice.id);
            }
            finish(request, () -> prompt.confirm(ids.toArray(new String[0])));
        }

        void displayMenu() {
            rows.clear();
            for (ChoicePrompt.Choice choice : menus.peek()) rows.add(new ChoiceRow(choice, false, 0));
            adapter.notifyDataSetChanged();
            list.setSelection(0);
            updateBackButton();
        }

        void back() {
            if (!current() || menus.size() <= 1) return;
            menus.pop();
            displayMenu();
        }

        void updateBackButton() {
            request.dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setVisibility(menus.size() > 1 ? View.VISIBLE : View.GONE);
        }

        int dp(int value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }

        View rowView(ChoiceRow row, View recycled) {
            int start = dp(16 + Math.min(row.depth, 4) * 16);
            if (row.choice.separator) {
                MaterialDivider divider = recycled instanceof MaterialDivider ? (MaterialDivider) recycled : new MaterialDivider(activity);
                divider.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, dp(1)));
                divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                return divider;
            }
            if (prompt.type != ChoicePrompt.Type.MENU && row.choice.items != null) {
                MaterialTextView heading = recycled instanceof MaterialTextView ? (MaterialTextView) recycled : new MaterialTextView(activity);
                heading.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall);
                heading.setText(row.choice.label);
                heading.setPaddingRelative(start, dp(12), dp(16), dp(12));
                androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
                return heading;
            }
            if (prompt.type == ChoicePrompt.Type.SINGLE) {
                MaterialRadioButton radio = recycled instanceof MaterialRadioButton ? (MaterialRadioButton) recycled : new MaterialRadioButton(activity);
                radio.setUseMaterialThemeColors(true);
                radio.setText(row.choice.label);
                radio.setChecked(selected.contains(row.choice.id));
                radio.setEnabled(!row.disabled);
                radio.setClickable(false);
                radio.setFocusable(false);
                radio.setMinHeight(dp(48));
                radio.setPaddingRelative(start, dp(4), dp(16), dp(4));
                return radio;
            }
            if (prompt.type == ChoicePrompt.Type.MULTIPLE) {
                MaterialCheckBox check = recycled instanceof MaterialCheckBox ? (MaterialCheckBox) recycled : new MaterialCheckBox(activity);
                check.setUseMaterialThemeColors(true);
                check.setText(row.choice.label);
                check.setChecked(selected.contains(row.choice.id));
                check.setEnabled(!row.disabled);
                check.setClickable(false);
                check.setFocusable(false);
                check.setMinHeight(dp(48));
                check.setPaddingRelative(start, dp(4), dp(16), dp(4));
                return check;
            }
            // Menu actions have checkmarks, not radio buttons or multi-select checkboxes.
            LinearLayout menu = new LinearLayout(activity);
            menu.setGravity(android.view.Gravity.CENTER_VERTICAL);
            menu.setMinimumHeight(dp(48));
            menu.setPaddingRelative(dp(16), dp(8), dp(16), dp(8));
            int color = com.google.android.material.color.MaterialColors.getColor(activity,
                com.google.android.material.R.attr.colorOnSurface, activity.getColor(R.color.snav_on_surface));
            ImageView checked = new ImageView(activity);
            checked.setImageResource(R.drawable.ms_check);
            checked.setImageTintList(android.content.res.ColorStateList.valueOf(color));
            checked.setVisibility(row.choice.selected ? View.VISIBLE : View.INVISIBLE);
            checked.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            menu.addView(checked, new LinearLayout.LayoutParams(dp(24), dp(24)));
            MaterialTextView label = new MaterialTextView(activity);
            label.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
            label.setTextColor(color);
            label.setText(row.choice.label);
            label.setPaddingRelative(dp(12), 0, dp(12), 0);
            menu.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
            if (row.choice.items != null) {
                ImageView arrow = new ImageView(activity);
                arrow.setImageResource(R.drawable.ms_chevron_right);
                arrow.setImageTintList(android.content.res.ColorStateList.valueOf(color));
                arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                menu.addView(arrow, new LinearLayout.LayoutParams(dp(20), dp(20)));
            }
            menu.setEnabled(!row.disabled);
            menu.setAlpha(row.disabled ? 0.38f : 1f);
            androidx.core.view.ViewCompat.setStateDescription(menu, row.choice.selected ? "Selecionado" : null);
            return menu;
        }
    }

    @Override public GeckoResult<PromptResponse> onBeforeUnloadPrompt(GeckoSession session, BeforeUnloadPrompt prompt) {
        if (!canPresentFor(session)) return GeckoResult.fromValue(prompt.dismiss());
        Pending request = begin(prompt);
        return show(request, builder("Sair desta página? Alterações não salvas podem ser perdidas.")
            .setPositiveButton("Sair", (dialog, which) -> finish(request, () -> prompt.confirm(AllowOrDeny.ALLOW)))
            .setNegativeButton("Ficar", (dialog, which) -> finish(request, () -> prompt.confirm(AllowOrDeny.DENY))));
    }

    @Override public GeckoResult<PromptResponse> onRepostConfirmPrompt(GeckoSession session, RepostConfirmPrompt prompt) {
        if (!canPresentFor(session)) return GeckoResult.fromValue(prompt.dismiss());
        Pending request = begin(prompt);
        return show(request, builder("Reenviar os dados deste formulário? Isso pode repetir uma operação.")
            .setPositiveButton("Reenviar", (dialog, which) -> finish(request, () -> prompt.confirm(AllowOrDeny.ALLOW)))
            .setNegativeButton("Cancelar", (dialog, which) -> finish(request, () -> prompt.confirm(AllowOrDeny.DENY))));
    }

    @Override public GeckoResult<PromptResponse> onFilePrompt(GeckoSession source, FilePrompt prompt) {
        if (!canPresentFor(source) || filePicker.isBusy() || prompt.type == FilePrompt.Type.FOLDER)
            return GeckoResult.fromValue(prompt.dismiss());
        Pending request = begin(prompt);
        String media = GeckoFilePicker.mediaType(prompt);
        boolean camera = media != null;
        if (camera && prompt.capture != FilePrompt.Capture.NONE) {
            launchFilePicker(request, prompt, GeckoFilePicker.Source.CAMERA);
        } else if (media != null) {
            String[] labels = camera ? new String[] {"Galeria", "Câmera", "Arquivos"} : new String[] {"Galeria", "Arquivos"};
            // AlertController shows its message INSTEAD of the item list when both
            // are supplied. Keep the origin title, but let the source rows be visible.
            show(request, builder(null)
                .setItems(labels, (dialog, which) -> launchFilePicker(request, prompt,
                    which == 0 ? GeckoFilePicker.Source.GALLERY
                        : camera && which == 1 ? GeckoFilePicker.Source.CAMERA : GeckoFilePicker.Source.FILES))
                .setNegativeButton("Cancelar", (dialog, which) -> finish(request, prompt::dismiss)));
        } else launchFilePicker(request, prompt, GeckoFilePicker.Source.FILES);
        return request.result;
    }

    private void launchFilePicker(Pending request, FilePrompt prompt, GeckoFilePicker.Source source) {
        if (pending != request) return;
        // Choosing a source must hide only the source dialog, not complete its Gecko request.
        if (request.dialog != null) {
            request.dialog.setOnCancelListener(null);
            request.dialog.setOnDismissListener(null);
            request.dialog.dismiss();
            request.dialog = null;
        }
        filePicker.start(prompt, source, () -> pending == request, files -> {
            if (files == null) finish(request, prompt::dismiss);
            else finish(request, () -> prompt.confirm(activity, files));
        }, session != null && session.getSettings().getUsePrivateMode());
    }

    void clearPrivateFiles() { filePicker.clearPrivateFiles(); }

    boolean hasExternalFileRequest() { return filePicker.isBusy(); }

    boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        return filePicker.onActivityResult(requestCode, resultCode, data);
    }

    boolean onRequestPermissionsResult(int requestCode) { return filePicker.onPermissionResult(requestCode); }

    void close() {
        cancelPending();
        filePicker.close();
        for (GeckoSession s : attachedSessions) {
            s.setPromptDelegate(null);
        }
        attachedSessions.clear();
    }
}

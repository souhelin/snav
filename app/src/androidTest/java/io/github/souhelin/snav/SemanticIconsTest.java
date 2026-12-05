package io.github.souhelin.snav;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Checks actual rendered silhouettes and the icons wired to each visible option. */
@RunWith(AndroidJUnit4.class)
public class SemanticIconsTest {
    private static void invoke(MainActivity activity, String name, Class<?>[] types, Object... args) {
        try {
            Method method = MainActivity.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(activity, args);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static Object field(MainActivity activity, String name) {
        try {
            Field field = MainActivity.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(activity);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static View findText(View root, String text) {
        if (root.getVisibility() != View.VISIBLE) return null;
        if (root instanceof TextView && text.contentEquals(((TextView) root).getText())) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = findText(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }

    private static Bitmap render(Drawable source) {
        assertNotNull(source);
        // Normalize tint and state: different colors must not disguise identical silhouettes.
        Drawable drawable = source.mutate();
        drawable.clearColorFilter();
        drawable.setTint(Color.BLACK);
        drawable.setState(new int[]{android.R.attr.state_enabled});
        drawable.setBounds(0, 0, 96, 96);
        Bitmap bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        drawable.draw(new Canvas(bitmap));
        return bitmap;
    }

    private static void assertRowIcon(MainActivity activity, View root, String title, int expected) {
        View label = findText(root, title);
        assertNotNull(title, label);
        View row = label;
        while (!row.isClickable() && row.getParent() instanceof View) row = (View) row.getParent();
        // Informational rows have no click action; their labels are nested in the list item.
        if (!(row instanceof ViewGroup) || !(((ViewGroup) row).getChildAt(0) instanceof ImageView)) {
            row = (View) label.getParent().getParent();
        }
        assertTrue(title, row instanceof ViewGroup);
        View leading = ((ViewGroup) row).getChildAt(0);
        assertTrue(title, leading instanceof ImageView);
        assertTrue("Ícone incorreto: " + title,
            render(((ImageView) leading).getDrawable()).sameAs(render(activity.getDrawable(expected))));
    }

    @Test public void semanticSymbolsHaveDistinctSilhouettesNotJustDifferentNamesOrColors() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                int[] resources = {R.drawable.ms_settings, R.drawable.ms_palette, R.drawable.ms_shield,
                    R.drawable.ms_folder, R.drawable.ms_description, R.drawable.ms_bolt,
                    R.drawable.ms_upload_file, R.drawable.ms_web, R.drawable.ms_info,
                    R.drawable.ms_download, R.drawable.ms_extension, R.drawable.ms_content_copy};
                List<Bitmap> rendered = new ArrayList<>();
                for (int resource : resources) {
                    Bitmap bitmap = render(activity.getDrawable(resource));
                    for (Bitmap previous : rendered) assertFalse("Símbolos diferentes não devem ter o mesmo desenho",
                        bitmap.sameAs(previous));
                    rendered.add(bitmap);
                }
            });
        }
    }

    @Test public void settingsAndMenuUseSemanticIcons() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                invoke(activity, "showScreen", new Class<?>[]{int.class}, 3);
                View root = activity.findViewById(R.id.linear33);
                assertRowIcon(activity, root, "Aparência", R.drawable.ms_palette);
                assertRowIcon(activity, root, "Privacidade", R.drawable.ms_visibility_off);
                assertRowIcon(activity, root, "Segurança", R.drawable.ms_shield);
                assertRowIcon(activity, root, "Notificações", R.drawable.ms_notifications);
                assertRowIcon(activity, root, "Downloads", R.drawable.ms_download);
                View advanced = findText(root, "Avançado");
                while (!advanced.isClickable()) advanced = (View) advanced.getParent();
                advanced.performClick();
                assertRowIcon(activity, activity.findViewById(R.id.snav_snackbar_host), "Copiar diagnóstico", R.drawable.ms_content_copy);
                activity.onBackPressed();
                assertTrue(render(((MaterialButton) activity.findViewById(R.id.button_default_browser)).getIcon())
                    .sameAs(render(activity.getDrawable(R.drawable.ms_web))));
                assertTrue(render(((MaterialButton) activity.findViewById(R.id.button_extensions)).getIcon())
                    .sameAs(render(activity.getDrawable(R.drawable.ms_extension))));
                invoke(activity, "showScreen", new Class<?>[]{int.class}, 1);
                invoke(activity, "showMenuBottomSheet", new Class<?>[0]);
                BottomSheetDialog sheet = (BottomSheetDialog) field(activity, "activeMenuSheet");
                try {
                    View menu = sheet.findViewById(com.google.android.material.R.id.design_bottom_sheet);
                    assertRowIcon(activity, menu, "Configurações", R.drawable.ms_settings);
                    assertRowIcon(activity, menu, "Configurar atalhos", R.drawable.ms_edit_square);
                } finally { sheet.dismiss(); }
            });
        }
    }

    @Test public void downloadAndExtensionOptionsDoNotReuseGenericSettingsSymbols() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                invoke(activity, "showDownloadInformation", new Class<?>[0]);
                ViewGroup host = activity.findViewById(R.id.snav_snackbar_host);
                View info = host.getChildAt(host.getChildCount() - 1);
                assertRowIcon(activity, info, "Local dos arquivos", R.drawable.ms_folder);
                assertRowIcon(activity, info, "Abrir arquivo", R.drawable.ms_open_in_browser);
                assertRowIcon(activity, info, "Excluir do dispositivo", R.drawable.ms_delete);
                assertRowIcon(activity, info, "Sobre esta lista", R.drawable.ms_info);
                ExtensionManager manager = (ExtensionManager) field(activity, "extensionManager");
                MainActivity.BrowserPanel panel = manager.show();
                assertNotNull(panel);
                assertRowIcon(activity, panel.frame, "Ações das extensões", R.drawable.ms_bolt);
                assertRowIcon(activity, panel.frame, "Instalar arquivo XPI", R.drawable.ms_upload_file);
                assertRowIcon(activity, panel.frame, "Sobre a compatibilidade", R.drawable.ms_info);
                panel.dismiss();
            });
        }
    }
}

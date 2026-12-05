"""Resource/geometry guards; rendered icons and actual rows are tested on Android."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[3]
MAIN = ROOT / 'app/src/main'
ANDROID = '{http://schemas.android.com/apk/res/android}'
APP = '{http://schemas.android.com/apk/res-auto}'


class SemanticIconResourcesTest(unittest.TestCase):
    def test_new_symbols_keep_rounded_vector_geometry(self):
        paths = set()
        for name in ('privacy_tip', 'cookie', 'lock', 'file_open', 'file_export',
                     'chevron_right', 'error', 'open_in_new'):
            with self.subTest(symbol=name):
                vector = ET.parse(MAIN / f'res/drawable/ms_{name}.xml').getroot()
                self.assertEqual('24dp', vector.get(ANDROID + 'width'))
                self.assertEqual('24dp', vector.get(ANDROID + 'height'))
                self.assertEqual('960', vector.get(ANDROID + 'viewportWidth'))
                self.assertEqual('960', vector.get(ANDROID + 'viewportHeight'))
                group = vector.find('group')
                self.assertEqual('960', group.get(ANDROID + 'translateY'))
                data = tuple(p.get(ANDROID + 'pathData') for p in group.findall('path'))
                self.assertTrue(data)
                self.assertNotIn(data, paths)
                paths.add(data)
                for path in group.findall('path'):
                    self.assertEqual('#FF000000', path.get(ANDROID + 'fillColor'))

    def test_search_removes_only_redundant_glyph_not_its_slot(self):
        layout = ET.parse(MAIN / 'res/layout/main.xml').getroot()
        nodes = {node.get(ANDROID + 'id'): node for node in layout.iter()}
        pill = nodes['@+id/search_input_pill']
        slot = pill[0]
        self.assertEqual('ImageView', slot.tag)
        self.assertEqual('@null', slot.get(ANDROID + 'src'))
        self.assertEqual('18dp', slot.get(ANDROID + 'layout_width'))
        self.assertEqual('18dp', slot.get(ANDROID + 'layout_height'))
        self.assertEqual('no', slot.get(ANDROID + 'importantForAccessibility'))
        self.assertEqual('10dp', nodes['@+id/edittext1'].get(ANDROID + 'layout_marginStart'))
        submit = nodes['@+id/image_search_action']
        self.assertEqual('@drawable/ms_search', submit.get(ANDROID + 'src'))
        self.assertEqual('44dp', submit.get(ANDROID + 'layout_width'))
        self.assertEqual('48dp', submit.get(ANDROID + 'layout_height'))
        self.assertEqual('12dp', submit.get(ANDROID + 'padding'))
        self.assertEqual('Pesquisar', submit.get(ANDROID + 'contentDescription'))
        self.assertEqual('@drawable/ms_privacy_tip',
                         nodes['@+id/button_home_privacy'].get(APP + 'icon'))

    def test_library_actions_do_not_reuse_download_history_or_delete_for_other_meanings(self):
        source = (MAIN / 'java/io/github/souhelin/snav/MainActivity.java').read_text()
        for symbol, label in (
            ('file_open', 'Importar favoritos'), ('file_export', 'Exportar favoritos'),
            ('delete', 'Remover dos recentes'), ('close', 'Fechar todas as abas'),
            ('tab_duplicate', 'Abrir em nova aba'), ('open_in_new', 'Abrir arquivo'),
        ):
            self.assertIn(f'R.drawable.ms_{symbol}, "{label}"', source)
        self.assertIn('importBtn.setIconResource(R.drawable.ms_file_open)', source)
        self.assertNotIn('R.drawable.ms_tab, "Abrir em nova aba"', source)
        self.assertIn('item, displayTitle, R.drawable.ms_language, R.drawable.ms_delete,', source)
        self.assertIn('createEmptyState(R.drawable.ms_error, "Não foi possível ler os downloads"', source)

    def test_notification_and_submenu_icons_stay_in_the_same_family(self):
        package = MAIN / 'java/io/github/souhelin/snav'
        self.assertIn('.setSmallIcon(R.drawable.ms_notifications)',
                      (package / 'WebNotificationBridge.java').read_text())
        self.assertIn('.setSmallIcon(R.drawable.ms_download)',
                      (package / 'MainActivity.java').read_text())
        self.assertIn('arrow.setImageResource(R.drawable.ms_chevron_right)',
                      (package / 'GeckoPromptController.java').read_text())

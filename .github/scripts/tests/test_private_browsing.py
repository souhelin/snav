"""Fail-closed private session/resource invariants, in addition to native Android tests."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[3]
MAIN = ROOT / 'app/src/main'
SOURCES = MAIN / 'java/io/github/souhelin/snav'
A = '{http://schemas.android.com/apk/res/android}'


class PrivateBrowsingPolicyTest(unittest.TestCase):
    def test_notification_endpoints_are_not_exported_and_use_a_declared_fgs_type(self):
        manifest = ET.parse(MAIN / 'AndroidManifest.xml').getroot()
        application = manifest.find('application')
        service = next(s for s in application.findall('service')
                       if s.get(A + 'name') == '.PrivateBrowsingService')
        self.assertEqual('false', service.get(A + 'exported'))
        self.assertEqual('specialUse', service.get(A + 'foregroundServiceType'))
        self.assertEqual('false', service.get(A + 'stopWithTask'))
        self.assertTrue(service.findall('property'))
        receiver = next(r for r in application.findall('receiver')
                        if r.get(A + 'name') == '.PrivateBrowsingService$CloseReceiver')
        self.assertEqual('false', receiver.get(A + 'exported'))
        source = (SOURCES / 'PrivateBrowsingService.java').read_text()
        self.assertIn('START_NOT_STICKY', source)
        self.assertNotIn('return START_STICKY', source)
        self.assertIn('PendingIntent.FLAG_IMMUTABLE', source)
        self.assertIn('NotificationCompat.VISIBILITY_SECRET', source)
        self.assertIn('onTaskRemoved', source)
        self.assertNotIn('GeckoSession(', source)
        self.assertNotIn('getCurrentUri', source)

    def test_private_native_flag_and_context_precede_open_and_cleanup_is_scoped(self):
        source = (SOURCES / 'GeckoEngineController.java').read_text()
        method = source.split('private GeckoSession createConfiguredSession(boolean privateMode)', 1)[1]
        method = method.split('private void syncTopLevelFromActiveState', 1)[0]
        self.assertLess(method.index('usePrivateMode(privateMode)'), method.index('tabSession.open(runtime)'))
        self.assertLess(method.index('settings.contextId(privateContextId)'), method.index('tabSession.open(runtime)'))
        self.assertIn('getPermissions(uri, contextId, privateMode)', source)
        cleanup = source.split('private void clearUnusedPrivateContext()', 1)[1].split('public GeckoSession replaceActive', 1)[0]
        self.assertIn('clearDataForSessionContext(privateContextId)', cleanup)
        self.assertNotIn('ClearFlags.ALL', cleanup)
        self.assertIn('getUsePrivateMode()', cleanup)

    def test_private_creation_is_gated_and_private_workers_revalidate_lifetime(self):
        source = (SOURCES / 'MainActivity.java').read_text()
        creation = source.split('private void createBrowserTab(String url, boolean privateMode)', 1)[1].split('private void closeBrowserTab', 1)[0]
        self.assertLess(creation.index('preparePrivateBrowsing(url)'), creation.index('browserTabs.add(created)'))
        self.assertIn('if (isPrivateTab()) return;', source)  # no normal-history suggestions
        self.assertIn('if (tab.privateMode) continue;', source)
        self.assertIn('privateDownloadResponses.contains(response)', source)
        self.assertIn('if (status.privateMode) return;', source)
        self.assertIn('clearPrivateFiles()', source)
        self.assertIn('Build.VERSION.SDK_INT >= 30 && geckoView != null) geckoView.setImportantForContentCapture', source)
        picker = (SOURCES / 'GeckoFilePicker.java').read_text()
        self.assertIn('privateMode && generation != privateGeneration', picker)
        self.assertIn('site_uploads/private-', picker)
        self.assertNotIn('takePersistableUriPermission', picker)

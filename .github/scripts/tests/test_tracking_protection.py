"""Source/resource policy checks only. These do NOT replace the real Gecko instrumentation."""
from pathlib import Path
import json
import re
import unittest
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[3]
JAVA = ROOT / 'app/src/main/java/io/github/souhelin/snav'
POLICY = (JAVA / 'TrackingProtectionPolicy.java').read_text()
ENGINE = (JAVA / 'GeckoEngineController.java').read_text()
ACTIVITY = (JAVA / 'MainActivity.java').read_text()


class TrackingProtectionPolicyTest(unittest.TestCase):
    def test_pinned_engine_and_only_native_configuration(self):
        self.assertIn("org.mozilla.geckoview:geckoview:161.0.20261130185826", (ROOT / 'app/build.gradle').read_text())
        self.assertIn('ContentBlocking.Settings.Builder()', POLICY)
        for feature in ('setAntiTracking', 'setEnhancedTrackingProtectionLevel',
                        'setEnhancedTrackingProtectionCategory', 'setCookieBehaviorPrivateMode',
                        'setBounceTrackingProtectionMode', 'setQueryParameterStrippingEnabled',
                        'setGlobalPrivacyControl', 'setFingerprintingProtection',
                        'setAllowListBaselineTrackingProtection', 'setAllowListConvenienceTrackingProtection'):
            self.assertIn(feature + '(', POLICY)
        self.assertNotRegex(POLICY, r'"(?:privacy\.|network\.cookie\.|urlclassifier\.)')
        self.assertNotIn('WebView', POLICY)

    def test_gecko_dependency_is_resolved_only_from_the_official_mozilla_repository(self):
        build = (ROOT / 'build.gradle').read_text()
        self.assertRegex(build, r"exclusiveContent\s*\{\s*forRepository\s*\{\s*maven\s*\{\s*url 'https://maven.mozilla.org/maven2/'")
        self.assertIn("filter { includeGroup('org.mozilla.geckoview') }", build)

    def test_modes_apply_before_open_and_existing_session_gates_remain_native(self):
        self.assertIn('strict ? ContentBlocking.EtpLevel.STRICT : ContentBlocking.EtpLevel.DEFAULT', POLICY)
        self.assertIn('ContentBlocking.EtpCategory.CUSTOM', POLICY)
        self.assertIn('ContentBlocking.AntiTracking.STRICT', POLICY)
        constructor = ENGINE.split('public GeckoEngineController(', 1)[1].split('private GeckoSession createConfiguredSession()', 1)[0]
        self.assertLess(constructor.index('TrackingProtectionPolicy.migrate'), constructor.index('createConfiguredSession();'))
        self.assertLess(constructor.index('trackingPolicy.apply(runtime.getSettings())'), constructor.index('createConfiguredSession();'))
        self.assertIn('tabSession.getSettings().setUseTrackingProtection(true)', ENGINE)
        self.assertNotIn('setUseTrackingProtection(false)', ENGINE)
        self.assertIn('for (GeckoSession candidate : sessions.keySet())', ENGINE)
        self.assertIn('ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS', POLICY)
        self.assertIn('ACCEPT_NON_TRACKERS', POLICY)
        self.assertNotIn('CookieBehavior.ACCEPT_ALL', POLICY)

    def test_site_exceptions_are_original_native_permissions_not_global_disable(self):
        method = ENGINE.split('public void setTrackingException(', 1)[1].split('private static boolean sameHttpsHost', 1)[0]
        self.assertIn('permission != getTrackingPermission(source)', method)
        self.assertIn('PERMISSION_TRACKING', method)
        self.assertIn('storageController.setPermission(permission', method)
        for forbidden in ('setUseTrackingProtection(false)', 'setAntiTracking(', 'fromJson(', 'setPrivateBrowsingPermanentPermission('):
            self.assertNotIn(forbidden, method)
        self.assertIn('state.trackingPermission = permission;', ENGINE)
        self.assertIn('state.trackingPermission = null;', ENGINE)
        self.assertIn('!permission.privateMode', ENGINE.split('getTrackingExceptions()', 1)[1])
        self.assertIn('contentBlockingController.sumAllTrackingDbEvents()', ENGINE)
        self.assertIn('contentBlockingController.clearTrackingDb()', ENGINE)

    def test_runtime_controller_is_obtained_on_ui_before_workers_are_created(self):
        constructor = ENGINE.split('public GeckoEngineController(', 1)[1].split('private GeckoSession createConfiguredSession()', 1)[0]
        self.assertEqual(1, ENGINE.count('runtime.getStorageController()'))
        self.assertIn('storageController = runtime.getStorageController();', constructor)
        self.assertLess(constructor.index('storageController = runtime.getStorageController();'),
                        constructor.index('storageThread.start();'))
        self.assertIn('trackingQuery(() -> storageController.getAllPermissions()', ENGINE)
        self.assertIn('storageController.getPermissions(uri, contextId, privateMode)', ENGINE)
        self.assertIn('StorageController storage = storageController;', ENGINE)

    def test_each_custom_option_has_a_supported_control_and_no_old_duplicate_master(self):
        keys = re.search(r'String\[\] KEYS = \{(.*?)\};', POLICY).group(1)
        self.assertEqual(10, len(re.findall(r'"[a-z]+"', keys)))
        self.assertNotIn('addTrackerBlockingPreference(', ACTIVITY)
        self.assertIn('showTrackingProtectionSettings', ACTIVITY)
        self.assertIn('setSingleChoiceItems(new String[]{"Normal (padrão)", "Rigoroso", "Personalizado"}', ACTIVITY)
        self.assertIn('Sites podem não respeitar o sinal', ACTIVITY)
        self.assertIn('Corrigir problemas principais', ACTIVITY)
        self.assertIn('Corrigir problemas adicionais', ACTIVITY)
        self.assertIn('não é uma segunda exceção granular por site', ACTIVITY)

    def test_classifier_fixture_uses_a_builtin_tracker_outside_all_fixture_sites(self):
        fixture = ROOT / 'app/src/androidTest/gecko-fixtures/tracking_protection_fixture'
        script = (fixture / 'probe.js').read_text()
        target = urlparse(re.search(r'script.src = "([^"]+)"', script).group(1))
        # Gecko 161 LookupCache.cpp initializes moztest-track-simple with these hosts.
        self.assertIn(target.hostname, {'itisatracker.org', 'trackertest.org'})
        manifest = json.loads((fixture / 'manifest.json').read_text())
        for pattern in manifest['content_scripts'][0]['matches']:
            site = urlparse(pattern).hostname
            self.assertNotEqual(site, target.hostname)
            self.assertFalse(target.hostname.endswith('.' + site))
            self.assertFalse(site.endswith('.' + target.hostname))
        test = (ROOT / 'app/src/androidTest/java/io/github/souhelin/snav/TrackingProtectionGeckoTest.java').read_text()
        self.assertIn(target.geturl(), test)

    def test_gecko_probe_is_test_only_https_and_has_real_classifier_and_cookie_assertions(self):
        fixture = ROOT / 'app/src/androidTest/gecko-fixtures/tracking_protection_fixture'
        manifest = json.loads((fixture / 'manifest.json').read_text())
        self.assertTrue(manifest['content_scripts'][0]['all_frames'])
        self.assertTrue(all(url.startswith('https://') for url in manifest['content_scripts'][0]['matches']))
        script = (fixture / 'probe.js').read_text()
        self.assertIn('document.cookie', script)
        self.assertIn('https://itisatracker.org/tracker.js', script)
        self.assertNotIn('http://', script)
        self.assertNotIn('tracking_protection_fixture', ENGINE)
        test = (ROOT / 'app/src/androidTest/java/io/github/souhelin/snav/TrackingProtectionGeckoTest.java').read_text()
        self.assertIn('onContentBlocked', test)
        self.assertIn('Cookie leaked across top-level sites', test)
        self.assertIn('An exception disabled protection for another domain', test)
        self.assertNotIn('Assume.', test)
        gradle = (ROOT / 'app/build.gradle').read_text()
        self.assertRegex(gradle, r"if \(project.hasProperty\('snavEmulatorTest'\)\) \{\s*debug.assets.srcDir\('src/androidTest/gecko-fixtures'\)")


if __name__ == '__main__':
    unittest.main()

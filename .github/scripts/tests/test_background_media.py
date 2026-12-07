"""Structural guards; real playback/focus/notification checks are in BackgroundMediaTest."""
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[3]
JAVA = ROOT / 'app/src/main/java/io/github/souhelin/snav'
ENGINE = (JAVA / 'GeckoEngineController.java').read_text()
BRIDGE = (JAVA / 'BrowserMediaCoordinator.java').read_text()
SERVICE = (JAVA / 'BrowserMediaService.java').read_text()
PLAYER = (JAVA / 'GeckoMediaPlayer.java').read_text()

class BackgroundMediaPolicyTest(unittest.TestCase):
    def test_native_transport_and_os_only_media3(self):
        self.assertIn('extends MediaSessionService', SERVICE)
        self.assertIn('extends SimpleBasePlayer', PLAYER)
        self.assertNotIn('ExoPlayer', (ROOT / 'app/build.gradle').read_text())
        self.assertIn('e.media.nextTrack()', PLAYER)
        self.assertIn('e.media.seekTo(', PLAYER)
        for event in ['onActivated', 'onDeactivated', 'onPlay', 'onPause', 'onStop', 'onMetadata', 'onFeatures', 'onPositionState']:
            self.assertIn(event, ENGINE)
    def test_switch_and_activity_inactivation_never_pause_media(self):
        switch = ENGINE.split('public void selectSession(', 1)[1].split('public void closeTabSession', 1)[0]
        inactive = ENGINE.split('public void setActive(', 1)[1].split('private void updateMediaPlaying', 1)[0]
        self.assertNotIn('.pause()', switch)
        self.assertNotIn('.pause()', inactive)
        self.assertIn('.suspendMediaWhenInactive(false)', ENGINE)
    def test_lifecycle_and_private_guards(self):
        self.assertIn('if (e == null || e.privateMode) return;', BRIDGE)
        self.assertIn('if (privateMode) return "Mídia anônima";', BRIDGE)
        self.assertIn('if (!e.privateMode && e.artworkData != null)', PLAYER)
        self.assertIn('mediaCoordinator.unregister(target)', ENGINE)
        self.assertIn('mediaCoordinator.unregister(tabSession)', ENGINE)
        self.assertIn('mediaCoordinator.unregister(s)', ENGINE)
        self.assertIn('START_NOT_STICKY', SERVICE)
        self.assertIn('controller.isTrusted()', SERVICE)
    def test_focus_and_power_lifetimes(self):
        self.assertIn('AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)', SERVICE)
        self.assertIn('AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK', SERVICE)
        self.assertIn('SYSTEM_AUDIO_FOCUS_TRANSIENT_LOSS', BRIDGE)
        self.assertIn('ACTION_AUDIO_BECOMING_NOISY', SERVICE)
        self.assertIn('abandonFocus(); releaseWakeLock();', SERVICE)
        manifest = (ROOT / 'app/src/main/AndroidManifest.xml').read_text()
        self.assertIn('FOREGROUND_SERVICE_MEDIA_PLAYBACK', manifest)
        self.assertIn('android:foregroundServiceType="mediaPlayback"', manifest)
        self.assertIn('android.permission.WAKE_LOCK', manifest)
    def test_fixture_is_test_only_and_no_production_js_transport(self):
        self.assertTrue((ROOT / 'app/src/androidTest/gecko-fixtures/media_playback_fixture/probe.js').exists())
        for source in (BRIDGE, SERVICE, PLAYER):
            self.assertNotIn('evaluateJavascript', source)
            self.assertNotIn('FileOutputStream', source)
        self.assertNotIn('media3-exoplayer', (ROOT / 'app/build.gradle').read_text())

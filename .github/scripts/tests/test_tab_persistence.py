"""Persistence/privacy invariants; native history/Keystore/process-death run on Android."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[3]
JAVA = ROOT / 'app/src/main/java/io/github/souhelin/snav'
MAIN = (JAVA / 'MainActivity.java').read_text()
STORE = (JAVA / 'TabStateStore.java').read_text()


class TabPersistencePolicyTest(unittest.TestCase):
    def test_native_format_is_official_and_never_manual_parcel(self):
        self.assertIn('state.toString()', STORE)
        self.assertIn('GeckoSession.SessionState.fromString(value)', STORE)
        for unsupported in ('Parcel.obtain', '.marshall(', '.unmarshall(', 'ObjectOutputStream'):
            self.assertNotIn(unsupported, MAIN + STORE)
        save_bundle = MAIN.split('@Override protected void onSaveInstanceState', 1)[1].split('@Override', 1)[0]
        self.assertNotIn('putParcelable("state"', save_bundle)
        self.assertIn('item.putString("id", tab.id)', save_bundle)

    def test_encrypted_atomic_bounded_storage_off_backup(self):
        for invariant in ('getNoBackupFilesDir()', 'AtomicFile', 'file.finishWrite(output)', 'file.failWrite(output)',
                          'AndroidKeyStore', 'AES/GCM/NoPadding', 'cipher.updateAAD', 'MAX_STATE_CHARS', 'MAX_FILE_BYTES',
                          'Executors.newSingleThreadExecutor', 'IO.execute(', 'if (!closed) callback.accept(result)'):
            self.assertIn(invariant, STORE)
        self.assertNotIn('Log.', STORE)

    def test_private_and_recent_tabs_are_excluded_from_disk_checkpoints(self):
        checkpoint = MAIN.split('private void persistTabStatesNow()', 1)[1].split('private void restoreBrowserTabStates()', 1)[0]
        self.assertIn('if (tab.privateMode) continue;', checkpoint)
        self.assertNotIn('recentlyClosedTabs', checkpoint)
        self.assertIn('new TabStateStore.Entry(tab.id, tab.url, state)', checkpoint)

    def test_restore_is_guarded_by_id_url_lifetime_and_native_state_events(self):
        restore = MAIN.split('private void restoreBrowserTabStates()', 1)[1].split('private Runnable activeTabsRefreshCallback', 1)[0]
        for invariant in ('isDestroyed()', 'tab.privateMode || !tab.restorePending', 'states.get(tab.id)',
                          'java.util.Objects.equals(tab.url, entry.url)', 'TabStateStore.matches(tab.state, tab.url)'):
            self.assertIn(invariant, restore)
        self.assertIn('onSessionStateChanged', MAIN)
        self.assertIn('checkpointBrowserTabs();', MAIN.split('protected void onPause()', 1)[1].split('protected void onStop()', 1)[0])

    def test_process_death_is_host_driven_not_simulated_by_activity_recreate(self):
        script = (ROOT / '.github/scripts/tab-process-restore-test.sh').read_text()
        self.assertIn('kill -9 "$pid"', script)
        self.assertIn('phase seed', script)
        self.assertIn('phase restore', script)
        self.assertIn('INSTRUMENTATION_FAILED', script)
        self.assertIn('TabProcessDeathTest', (ROOT / '.github/scripts/android-emulator-tests.sh').read_text())

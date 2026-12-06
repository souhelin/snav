"""Tab preview invariants complement the compositor/progress Android tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[3]
JAVA = ROOT / 'app/src/main/java/io/github/souhelin/snav'
MAIN = (JAVA / 'MainActivity.java').read_text()
ENGINE = (JAVA / 'GeckoEngineController.java').read_text()


class TabExperiencePolicyTest(unittest.TestCase):
    def test_capture_is_bound_to_identity_document_and_lifecycle_not_just_url(self):
        source = MAIN.split('private boolean validThumbnailSource', 1)[1].split('private void scheduleTabThumbnail', 1)[0]
        for guard in ('!tab.privateMode', '!isDestroyed()', 'activityResumed', 'browserTabs.contains(tab)',
                      'tab.geckoSession == source', 'tab.thumbnailRevision == revision',
                      'geckoView.getSession() == source', '!geckoEngine.isPageLoading(source)',
                      '!geckoEngine.needsContentRecovery(source)'):
            self.assertIn(guard, source)
        self.assertIn('if (thumbnailCapturePending) { thumbnailCaptureAgain = true; return; }', MAIN)
        self.assertIn('tab.capturedThumbnailRevision == revision', MAIN)

    def test_resize_is_off_ui_and_unpublished_bitmaps_are_recycled(self):
        capture = MAIN.split('private void captureActiveTabThumbnail', 1)[1].split('private void releaseTabThumbnail', 1)[0]
        self.assertIn('thumbnailExecutor.execute(() ->', capture)
        self.assertIn('finally { raw.recycle(); }', capture)
        self.assertIn('compact.recycle(); finishThumbnailCapture(); return;', capture)
        self.assertIn('thumbnailHandler.post(() ->', capture)
        self.assertEqual(1, MAIN.count('geckoView.capturePixels()'))
        self.assertIn('Bitmap.Config.RGB_565', MAIN.split('private static Bitmap createTabThumbnail', 1)[1])

    def test_load_progress_comes_from_each_native_session_without_grid_rebuilds(self):
        update = MAIN.split('private void updateTabCard(', 1)[1].split('private MaterialCardView createTabCardView', 1)[0]
        self.assertIn('geckoEngine.isPageLoading(tab.geckoSession)', update)
        self.assertIn('geckoEngine.getLoadProgress(tab.geckoSession)', update)
        self.assertIn('views.loading.setProgressCompat', update)
        self.assertNotIn('removeAllViews', update)
        self.assertIn('notifyTabLoadChanged(currentSession)', ENGINE)
        self.assertIn('notifyTabLoadChanged(target)', ENGINE)

    def test_thumbnails_never_enter_persistence_or_private_cards(self):
        self.assertNotIn('Bitmap', (JAVA / 'TabStateStore.java').read_text())
        update = MAIN.split('private void updateTabCard(', 1)[1].split('private MaterialCardView createTabCardView', 1)[0]
        self.assertIn('!tab.privateMode && !blank && tab.thumbnail != null', update)
        self.assertNotIn('FileOutputStream', MAIN.split('private void captureActiveTabThumbnail', 1)[1].split('private static Bitmap createTabThumbnail', 1)[0])

    def test_panel_and_activity_release_view_references_without_recycling_drawn_bitmaps(self):
        release = MAIN.split('private void releaseTabThumbnail', 1)[1].split('private static Bitmap createTabThumbnail', 1)[0]
        self.assertIn('tab.thumbnail = null', release)
        self.assertIn('views.preview.setImageDrawable(null)', release)
        self.assertIn('views.bitmap = null', release)
        self.assertNotIn('tab.thumbnail.recycle()', MAIN)
        destroy = MAIN.split('protected void onDestroy()', 1)[1].split('private final Handler progressHandler', 1)[0]
        self.assertIn('thumbnailExecutor.shutdown()', destroy)
        self.assertIn('clearTabCardBindings()', destroy)

"""Stage-1 tab invariants; native operations are exercised by TabManagementTest."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[3]
SOURCE = (ROOT / 'app/src/main/java/io/github/souhelin/snav/MainActivity.java').read_text()


def method(start, end):
    return SOURCE.split(start, 1)[1].split(end, 1)[0]


class TabManagementPolicyTest(unittest.TestCase):
    def test_reorder_moves_identity_without_touching_the_engine(self):
        move = method('private boolean moveBrowserTab(', 'private void closeOtherBrowserTabs(')
        self.assertIn('browserTabs.remove(from)', move)
        self.assertIn('browserTabs.add(to, moved)', move)
        self.assertIn('browserTabs.indexOf(selected)', move)
        self.assertIn('persistBrowserTabs()', move)
        self.assertNotIn('geckoEngine.', move)

    def test_closed_snapshots_never_include_private_tabs_sessions_or_bitmaps(self):
        remember = method('private void rememberClosedBrowserTab(', 'private void duplicateBrowserTab(')
        self.assertLess(remember.index('if (tab.privateMode) return;'), remember.index('recentlyClosedTabs.add('))
        self.assertIn('recentlyClosedTabs.size() > 12', remember)
        copy = method('private BrowserTab copyBrowserTab(', 'private void rememberClosedBrowserTab(')
        self.assertIn('new GeckoSession.SessionState(state)', copy)
        self.assertIn('java.util.Objects.equals(url, state.get(currentIndex).getUri())', copy)
        self.assertNotIn('copy.geckoSession =', copy)
        self.assertNotIn('copy.thumbnail =', copy)
        persist = method('private void persistBrowserTabs()', 'private Runnable activeTabsRefreshCallback')
        self.assertNotIn('recentlyClosedTabs', persist)
        destroy = method('protected void onDestroy()', 'private final Handler progressHandler')
        self.assertIn('recentlyClosedTabs.clear()', destroy)
        clear = method('private void clearGeckoBrowsingData()', 'private void ', )
        self.assertIn('recentlyClosedTabs.clear()', clear)

    def test_duplicate_and_reopen_preserve_the_shared_session_manager_and_limit(self):
        duplicate = method('private void duplicateBrowserTab(', 'private void reopenClosedBrowserTab(')
        reopen = method('private void reopenClosedBrowserTab(', 'private boolean moveBrowserTab(')
        for operation in (duplicate, reopen):
            self.assertIn('browserTabs.size() >= 12', operation)
            self.assertIn('switchBrowserTab(browserTabs.size() - 1)', operation)
            self.assertNotIn('new GeckoSession(', operation)
            self.assertNotIn('new GeckoRuntime(', operation)
        self.assertLess(duplicate.index('preparePrivateBrowsing(source.url)'), duplicate.index('browserTabs.add(copy)'))
        self.assertLess(reopen.index('browserTabs.size() >= 12'), reopen.index('recentlyClosedTabs.remove('))

    def test_drag_is_local_empty_payload_and_search_is_not_reorderable(self):
        drag = method('private void bindTabReordering(', 'private MaterialCardView createTabCardView(')
        self.assertIn('android.content.ClipData.newPlainText("", "")', drag)
        self.assertNotIn('DRAG_FLAG_GLOBAL', drag)
        self.assertIn('browserTabs.indexOf(event.getLocalState())', drag)
        self.assertIn('Mover aba para antes', drag)
        self.assertIn('Mover aba para depois', drag)
        self.assertIn('matchedIndices, columnCount[0], false,', SOURCE)
        self.assertIn('allIndices, columnCount[0], true,', SOURCE)

    def test_card_callbacks_find_the_current_identity_instead_of_captured_index(self):
        card = method('private MaterialCardView createTabCardView(', 'private void addLibraryAction(')
        self.assertIn('int currentIndex = browserTabs.indexOf(tab)', card)
        self.assertIn('closeBrowserTab(browserTabs.indexOf(tab))', card)
        self.assertNotIn('onSelectTab.accept(tabIndex)', card)

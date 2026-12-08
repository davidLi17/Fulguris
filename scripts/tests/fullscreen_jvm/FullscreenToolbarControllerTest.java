package fulguris.view;

import android.animation.LayoutTransition;
import android.app.Activity;
import android.app.Application;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Only the fullscreen toolbar transfer: no browser, network, device or other APK variant. */
@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, manifest = Config.NONE, sdk = 35)
public class FullscreenToolbarControllerTest {
    private Activity activity;
    private FrameLayout root, home, host;
    private LinearLayout inline;
    private View toolbar, outside;
    private ImageButton button;
    private FullscreenToolbarController controller;

    @Before public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        root = new FrameLayout(activity);
        inline = new LinearLayout(activity);
        inline.setOrientation(LinearLayout.VERTICAL);
        inline.setLayoutTransition(new LayoutTransition());
        root.addView(inline, new FrameLayout.LayoutParams(-1, -1));
        toolbar = new View(activity);
        inline.addView(toolbar, new LinearLayout.LayoutParams(-1, 40));
        home = new FrameLayout(activity);
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));
        host = new FrameLayout(activity);
        home.addView(host, new FrameLayout.LayoutParams(-1, -1));
        outside = new View(activity);
        host.addView(outside, new FrameLayout.LayoutParams(-1, -1));
        button = new ImageButton(activity);
        host.addView(button, new FrameLayout.LayoutParams(32, 32));
        controller = new FullscreenToolbarController(toolbar, host, button, outside,
                () -> { controller.open(); return kotlin.Unit.INSTANCE; },
                () -> { controller.close(); return kotlin.Unit.INSTANCE; });
        activity.setContentView(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 800, 1200);
    }

    @Test public void enterWhileRemovalAnimationStillOwnsToolbar() {
        // LayoutTransition retains parent until endViewTransition; no timing dependency.
        inline.startViewTransition(toolbar);
        controller.activate();
        assertSame(host, toolbar.getParent());
        assertTrue(controller.isActive());
        assertEquals(View.GONE, toolbar.getVisibility());
    }

    @Test public void exitWhileOverlayIsTransitioning() {
        controller.activate();
        host.startViewTransition(toolbar);
        controller.restoreInline();
        assertSame(inline, toolbar.getParent());
        assertTrue(toolbar.getLayoutParams() instanceof LinearLayout.LayoutParams);
        assertEquals(View.VISIBLE, toolbar.getVisibility());
        assertFalse(controller.isActive());
    }

    @Test public void rotateAndRepeatedlyToggleWithoutWaitingForAnimations() {
        for (int i = 0; i < 10; i++) {
            controller.activate();
            controller.open();
            controller.restoreInline(); // configuration refresh before re-entering fullscreen
            controller.activate();
            root.layout(0, 0, 1200, 800);
            assertSame(host, toolbar.getParent());
            assertFalse(controller.isExpanded());
            controller.restoreInline();
        }
        assertEquals(1, inline.getChildCount());
        assertSame(inline, toolbar.getParent());
    }

    @Test public void restartWithSavedFullscreenFlagUsesNewHierarchy() {
        controller.activate();
        FrameLayout oldHost = host;
        setUp(); // a new Activity and new binding/controller, saved preference remains true
        controller.activate();
        assertNotSame(oldHost, toolbar.getParent());
        assertSame(host, toolbar.getParent());
        controller.restoreInline();
        assertSame(inline, toolbar.getParent());
    }

    @Test public void menuOpenThenExitRestoresInlineAndCanReenter() {
        controller.activate();
        button.performClick();
        assertTrue(controller.isExpanded());
        controller.restoreInline();
        assertFalse(controller.isExpanded());
        assertEquals(View.GONE, host.getVisibility());
        controller.activate();
        button.performClick();
        outside.performClick();
        assertFalse(controller.isExpanded());
    }

    @Test public void videoHostCanMoveWhilePreviousParentIsTransitioning() {
        controller.activate();
        FrameLayout video = new FrameLayout(activity);
        root.addView(video);
        home.startViewTransition(host);
        controller.moveHostTo(video);
        video.startViewTransition(host);
        controller.moveHostTo(null);
        assertSame(home, host.getParent());
        assertSame(host, toolbar.getParent());
    }

    @Test public void configurationReorderEndsOldTransitionAndPreservesLayoutParams() {
        View sibling = new View(activity);
        inline.addView(sibling);
        ViewGroup.LayoutParams original = toolbar.getLayoutParams();
        inline.startViewTransition(toolbar);
        ImmediateViewTransferKt.reorderImmediately(toolbar, 1);
        assertSame(inline, toolbar.getParent());
        assertSame(original, toolbar.getLayoutParams());
        assertEquals(1, inline.indexOfChild(toolbar));
        ImmediateViewTransferKt.reorderImmediately(toolbar, 0);
        assertEquals(0, inline.indexOfChild(toolbar));
        assertEquals(2, inline.getChildCount());
        assertNotNull(inline.getLayoutTransition());
    }

    @Test public void phonePortraitWithoutTabStripSurvivesAnimatedFullscreenTransfers() {
        verifyFormFactorToolbar(false, 390, 844);
    }

    @Test public void tabletWithTabStripKeepsBothRowsAcrossFullscreenAndRotation() {
        verifyFormFactorToolbar(true, 960, 1280);
    }

    /** Match toolbar.xml's parent/child structure; no browser Activity or tab adapter is loaded. */
    private void verifyFormFactorToolbar(boolean tablet, int widthDp, int heightDp) {
        inline.setLayoutTransition(null);
        inline.removeAllViews();
        LinearLayout toolbarRoot = new LinearLayout(activity);
        toolbarRoot.setOrientation(LinearLayout.VERTICAL);
        FrameLayout tabContainer = new FrameLayout(activity);
        View tabStrip = new View(activity); // TabsDesktopView's outer geometry only
        tabContainer.addView(tabStrip, new FrameLayout.LayoutParams(-1, dp(42)));
        tabContainer.setVisibility(tablet ? View.VISIBLE : View.GONE);
        toolbarRoot.addView(tabContainer, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout addressRow = new LinearLayout(activity);
        addressRow.setOrientation(LinearLayout.HORIZONTAL);
        addressRow.addView(new View(activity), new LinearLayout.LayoutParams(0, dp(40), 1f));
        for (int i = 0; i < 3; i++) {
            addressRow.addView(new ImageButton(activity), new LinearLayout.LayoutParams(dp(40), dp(40)));
        }
        toolbarRoot.addView(addressRow, new LinearLayout.LayoutParams(-1, dp(40)));
        toolbarRoot.addView(new View(activity), new LinearLayout.LayoutParams(-1, dp(2)));
        toolbar = toolbarRoot;
        inline.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));
        View page = new View(activity);
        inline.addView(page, new LinearLayout.LayoutParams(-1, 0, 1f));
        inline.setLayoutTransition(new LayoutTransition());
        controller = new FullscreenToolbarController(toolbar, host, button, outside,
                () -> { controller.open(); return kotlin.Unit.INSTANCE; },
                () -> { controller.close(); return kotlin.Unit.INSTANCE; });
        controller.restoreInline();
        measureRoot(widthDp, heightDp);
        int toolbarHeight = dp(tablet ? 84 : 42); // optional 42dp tabs + 40dp address + 2dp progress
        assertEquals(toolbarHeight, toolbar.getMeasuredHeight());
        ViewGroup.LayoutParams original = toolbar.getLayoutParams();
        for (int i = 0; i < 4; i++) {
            inline.startViewTransition(toolbar);
            controller.activate();
            measureRoot(widthDp, heightDp);
            assertSame(host, toolbar.getParent());
            assertEquals(View.GONE, toolbar.getVisibility());
            int fullscreenPageHeight = page.getHeight();
            button.performClick();
            measureRoot(widthDp, heightDp);
            assertEquals(fullscreenPageHeight, page.getHeight()); // overlay does not resize the page
            assertSame(toolbarRoot, tabContainer.getParent());
            assertSame(tabContainer, tabStrip.getParent());
            assertEquals(tablet ? View.VISIBLE : View.GONE, tabContainer.getVisibility());
            assertEquals(toolbarHeight, toolbar.getMeasuredHeight());
            assertEquals(dp(40), addressRow.getMeasuredHeight());
            assertEquals(4, addressRow.getChildCount());
            controller.restoreInline(); // same sequence as configuration refresh
            measureRoot(heightDp, widthDp);
            controller.activate();
            measureRoot(heightDp, widthDp);
            assertSame(host, toolbar.getParent());
            assertFalse(controller.isExpanded());
            controller.open();
            measureRoot(heightDp, widthDp);
            assertEquals(toolbarHeight, toolbar.getMeasuredHeight());
            host.startViewTransition(toolbar);
            controller.restoreInline();
            measureRoot(widthDp, heightDp);
            assertSame(inline, toolbar.getParent());
            assertSame(original, toolbar.getLayoutParams());
            assertEquals(0, inline.indexOfChild(toolbar));
            assertEquals(2, inline.getChildCount());
            assertEquals(toolbarHeight, toolbar.getMeasuredHeight());
        }
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private void measureRoot(int widthDp, int heightDp) {
        root.measure(View.MeasureSpec.makeMeasureSpec(dp(widthDp), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(dp(heightDp), View.MeasureSpec.EXACTLY));
        root.layout(0, 0, dp(widthDp), dp(heightDp));
    }
}

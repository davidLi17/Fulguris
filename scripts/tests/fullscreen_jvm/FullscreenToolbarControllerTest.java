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
}

package com.prdev.solidaryhands;

import android.app.Instrumentation;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class HomeLayoutTest {
    @Test
    public void statusBarLeavesRoomForContentAndNavigation() {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.runOnMainSync(() -> {
            ContextThemeWrapper context = new ContextThemeWrapper(
                    instrumentation.getTargetContext(), R.style.Theme_Solidaryhands);
            View root = LayoutInflater.from(context).inflate(R.layout.activity_home, null);
            View statusBar = root.findViewById(R.id.homeStatusBar);
            float density = context.getResources().getDisplayMetrics().density;
            int topPadding = Math.round(36 * density);
            statusBar.setPadding(0, topPadding, 0, 0);

            int width = Math.round(360 * density);
            int height = Math.round(800 * density);
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);

            assertEquals(topPadding, statusBar.getHeight());
            assertTrue(root.findViewById(R.id.homeScroll).getHeight() > 0);
            View navigation = root.findViewById(R.id.homeBottomNav);
            assertTrue(navigation.getHeight() > 0);
            assertTrue(navigation.getBottom() <= height);
        });
    }
}

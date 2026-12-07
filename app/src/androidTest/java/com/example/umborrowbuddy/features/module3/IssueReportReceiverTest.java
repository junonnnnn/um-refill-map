package com.example.umborrowbuddy.features.module3;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.umborrowbuddy.features.module2.StationReportContract;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

@RunWith(AndroidJUnit4.class)
public class IssueReportReceiverTest {
    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void module2ReportIntentResolvesToTheNonExportedModule3Activity() {
        ResolveInfo info = context.getPackageManager().resolveActivity(
                StationReportContract.forStation(context, "fsktm-001"), PackageManager.MATCH_DEFAULT_ONLY);

        assertNotNull("Module 2's REPORT_ISSUE intent has no receiver", info);
        assertEquals(IssueReportActivity.class.getName(), info.activityInfo.name);
        assertFalse(info.activityInfo.exported);
    }
}

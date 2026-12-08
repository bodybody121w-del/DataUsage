package com.abdo.datausage;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private TextView tv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tv = new TextView(this);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(40, 40, 40, 40);
        tv.setTextSize(14);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(tv);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!hasUsageAccess()) {
            tv.setText("This app needs Usage Access to read per-app data usage.\n\n"
                    + "Tap this text to open Settings, find \"Data Usage\" in the list, "
                    + "turn on \"Permit usage access\", then come back.");
            tv.setOnClickListener(v ->
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        } else {
            tv.setOnClickListener(null);
            tv.setText(buildReport());
        }
    }

    private boolean hasUsageAccess() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private String buildReport() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long start = c.getTimeInMillis();
        long end = System.currentTimeMillis();

        Map<Integer, Long> perUid = new HashMap<>();
        NetworkStatsManager nsm =
                (NetworkStatsManager) getSystemService(Context.NETWORK_STATS_SERVICE);
        addStats(nsm, ConnectivityManager.TYPE_MOBILE, start, end, perUid);
        addStats(nsm, ConnectivityManager.TYPE_WIFI, start, end, perUid);

        List<Map.Entry<Integer, Long>> list = new ArrayList<>(perUid.entrySet());
        list.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));

        StringBuilder sb = new StringBuilder("Data usage today\n\n");
        PackageManager pm = getPackageManager();
        long total = 0;
        for (Map.Entry<Integer, Long> e : list) {
            long bytes = e.getValue();
            if (bytes <= 0) continue;
            total += bytes;
            sb.append(pad(appName(pm, e.getKey()), 22)).append(fmt(bytes)).append('\n');
        }
        sb.append("\nTotal: ").append(fmt(total));
        return sb.toString();
    }

    private void addStats(NetworkStatsManager nsm, int networkType, long start, long end,
                          Map<Integer, Long> perUid) {
        try {
            NetworkStats stats = nsm.querySummary(networkType, null, start, end);
            NetworkStats.Bucket bucket = new NetworkStats.Bucket();
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket);
                long b = bucket.getRxBytes() + bucket.getTxBytes();
                int uid = bucket.getUid();
                perUid.put(uid, (perUid.containsKey(uid) ? perUid.get(uid) : 0L) + b);
            }
            stats.close();
        } catch (Exception ignored) {
        }
    }
private String appName(PackageManager pm, int uid) {
        String[] pkgs = pm.getPackagesForUid(uid);
        if (pkgs != null && pkgs.length > 0) {
            try {
                return pm.getApplicationLabel(pm.getApplicationInfo(pkgs[0], 0)).toString();
            } catch (Exception e) {
                return pkgs[0];
            }
        }
        return "System (uid " + uid + ")";
    }

    private static String fmt(long bytes) {
        double mb = bytes / (1024.0 * 1024.0);
        if (mb >= 1024) return String.format(Locale.US, "%8.2f GB", mb / 1024.0);
        return String.format(Locale.US, "%8.1f MB", mb);
    }

    private static String pad(String s, int width) {
        if (s.length() > width) s = s.substring(0, width - 1) + "...";
        return String.format("%-" + width + "s", s);
    }
}

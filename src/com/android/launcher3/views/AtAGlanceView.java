/*
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.launcher3.views;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import com.android.launcher3.CellLayout;
import com.android.launcher3.R;
import com.android.launcher3.ShortcutAndWidgetContainer;
import com.android.launcher3.celllayout.CellLayoutLayoutParams;

import java.util.concurrent.TimeUnit;

/** Date plus one contextual line (charging or next alarm) on the first workspace page. */
public class AtAGlanceView extends LinearLayout
        implements ViewTreeObserver.OnPreDrawListener {

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                mBattery = intent;
            }
            updateInfo();
        }
    };

    private Intent mBattery;
    private View mInfoRow;
    private TextView mInfo;

    public AtAGlanceView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        TextClock date = findViewById(R.id.at_a_glance_date);
        String pattern = DateFormat.getBestDateTimePattern(
                getResources().getConfiguration().getLocales().get(0), "EEEEdMMM");
        date.setFormat12Hour(pattern);
        date.setFormat24Hour(pattern);
        mInfoRow = findViewById(R.id.at_a_glance_info_row);
        mInfo = findViewById(R.id.at_a_glance_info);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        Intent sticky = getContext().registerReceiver(
                mReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        if (sticky != null) {
            mBattery = sticky;
        }
        getViewTreeObserver().addOnPreDrawListener(this);
        updateInfo();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        getContext().unregisterReceiver(mReceiver);
        getViewTreeObserver().removeOnPreDrawListener(this);
    }

    /** Icons and widgets win: hide while anything occupies the top row. */
    @Override
    public boolean onPreDraw() {
        ShortcutAndWidgetContainer items =
                ((CellLayout) getParent()).getShortcutsAndWidgets();
        boolean occupied = false;
        for (int i = 0; i < items.getChildCount(); i++) {
            if (items.getChildAt(i).getLayoutParams() instanceof CellLayoutLayoutParams lp) {
                occupied |= lp.getCellY() == 0;
            }
        }
        int visibility = occupied ? INVISIBLE : VISIBLE;
        if (getVisibility() != visibility) {
            setVisibility(visibility);
        }
        return true;
    }

    private void updateInfo() {
        String text = null;
        int status = mBattery == null ? -1
                : mBattery.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (status == BatteryManager.BATTERY_STATUS_CHARGING) {
            int level = mBattery.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
            int scale = mBattery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            text = getContext().getString(R.string.at_a_glance_charging, level * 100 / scale);
        } else {
            AlarmManager.AlarmClockInfo alarm =
                    getContext().getSystemService(AlarmManager.class).getNextAlarmClock();
            if (alarm != null && alarm.getTriggerTime() - System.currentTimeMillis()
                    < TimeUnit.DAYS.toMillis(1)) {
                text = getContext().getString(R.string.at_a_glance_alarm,
                        DateFormat.getTimeFormat(getContext()).format(alarm.getTriggerTime()));
            }
        }
        mInfo.setText(text);
        mInfoRow.setVisibility(text == null ? GONE : VISIBLE);
    }
}

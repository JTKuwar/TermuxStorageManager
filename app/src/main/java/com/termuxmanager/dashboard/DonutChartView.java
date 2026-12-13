/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.dashboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Small dependency-free donut chart. It is intentionally non-animated and draws a maximum of a
 * few slices, which is all this dashboard needs.
 */
public final class DonutChartView extends View {
    public static final class Slice {
        private final String label;
        private final long value;
        private final int color;

        public Slice(String label, long value, int color) {
            this.label = label;
            this.value = Math.max(0L, value);
            this.color = color;
        }

        public String getLabel() {
            return label;
        }

        public long getValue() {
            return value;
        }

        public int getColor() {
            return color;
        }
    }

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerValuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private List<Slice> slices = Collections.emptyList();
    private String centerValue = "";
    private String centerLabel = "";
    private int trackColor = 0xFF1D2A36;

    public DonutChartView(Context context) {
        super(context);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setColor(trackColor);
        trackPaint.setStrokeCap(Paint.Cap.BUTT);
        centerValuePaint.setTextAlign(Paint.Align.CENTER);
        centerValuePaint.setFakeBoldText(true);
        centerValuePaint.setColor(0xFFE6EDF3);
        centerLabelPaint.setTextAlign(Paint.Align.CENTER);
        centerLabelPaint.setColor(0xFF8B98A5);
    }

    public void setTrackColor(int color) {
        this.trackColor = color;
        trackPaint.setColor(color);
        invalidate();
    }

    public void setData(List<Slice> newSlices, String value, String label) {
        this.slices = newSlices == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(newSlices));
        this.centerValue = value == null ? "" : value;
        this.centerLabel = label == null ? "" : label;

        long total = 0L;
        StringBuilder description = new StringBuilder();
        for (Slice slice : this.slices) {
            total += slice.getValue();
        }
        if (total > 0L) {
            for (Slice slice : this.slices) {
                if (slice.getValue() <= 0L) {
                    continue;
                }
                long percent = Math.round(slice.getValue() * 100.0 / total);
                if (description.length() > 0) {
                    description.append(", ");
                }
                description.append(String.format(Locale.US, "%s %d%%",
                        slice.getLabel(), percent));
            }
        }
        setContentDescription(description.length() == 0
                ? label
                : label + ": " + description);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        int height = getHeight() - getPaddingTop() - getPaddingBottom();
        if (width <= 0 || height <= 0) {
            return;
        }
        float diameter = Math.min(width, height);
        float strokeWidth = diameter * 0.135f;
        float radius = (diameter - strokeWidth) / 2f;
        float centerX = getPaddingLeft() + width / 2f;
        float centerY = getPaddingTop() + height / 2f;

        arcPaint.setStrokeWidth(strokeWidth);
        trackPaint.setStrokeWidth(strokeWidth);
        canvas.drawCircle(centerX, centerY, radius, trackPaint);

        long total = 0L;
        for (Slice slice : slices) {
            total += slice.getValue();
        }
        if (total > 0L) {
            arcBounds.set(centerX - radius, centerY - radius,
                    centerX + radius, centerY + radius);
            float angle = -90f;
            int visibleSlices = 0;
            for (Slice slice : slices) {
                if (slice.getValue() > 0L) {
                    visibleSlices++;
                }
            }
            float gap = visibleSlices > 2 ? 1.2f : 0f;
            for (Slice slice : slices) {
                if (slice.getValue() <= 0L) {
                    continue;
                }
                float sweep = (float) (slice.getValue() * 360.0 / total);
                arcPaint.setColor(slice.getColor());
                float drawSweep = Math.max(0f, sweep - gap);
                canvas.drawArc(arcBounds, angle + gap / 2f, drawSweep, false, arcPaint);
                angle += sweep;
            }
        }

        if (!centerValue.isEmpty()) {
            centerValuePaint.setTextSize(diameter * 0.145f);
            float valueY = centerY + centerValuePaint.getTextSize() * 0.22f;
            canvas.drawText(centerValue, centerX, valueY, centerValuePaint);
        }
        if (!centerLabel.isEmpty()) {
            centerLabelPaint.setTextSize(diameter * 0.052f);
            canvas.drawText(centerLabel, centerX, centerY + diameter * 0.13f,
                    centerLabelPaint);
        }
    }
}

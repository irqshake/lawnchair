package app.lawnchair.clockface.plugin;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import app.lawnchair.clockface.ClockFaceContract;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Programmatic lockscreen clock face used by the Motorola clock-face plugin. */
final class ClockFaceView extends LinearLayout {
    private int mColor;
    private int mStyle;
    private String mFace;
    private TextClock mTimeView;
    private TextView mDateView;
    private AnalogClockView mAnalogView;

    ClockFaceView(Context context, String face) {
        super(context);
        mColor = ClockFaceContract.colorFor(face);
        mFace = ClockFaceContract.normalize(face);
        mStyle = 2;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setClipChildren(false);
        setClipToPadding(false);
        int padding = dp(8);
        setPadding(padding, padding, padding, padding);
        setMinimumWidth(dp(220));
        setMinimumHeight(dp(220));
        buildFace();
    }

    void setFace(String face) {
        String normalized = ClockFaceContract.normalize(face);
        if (normalized.equals(mFace)) {
            return;
        }
        mFace = normalized;
        mColor = ClockFaceContract.colorFor(mFace);
        buildFace();
    }

    void setClockStyle(int style) {
        mStyle = style;
        applyStyle();
    }

    void updateTime() {
        if (mDateView != null) {
            mDateView.setText(formatDate());
        }
        if (mAnalogView != null) {
            mAnalogView.invalidate();
        }
        if (mTimeView != null) {
            mTimeView.invalidate();
        }
    }

    void release() {
        removeAllViews();
        mTimeView = null;
        mDateView = null;
        mAnalogView = null;
    }

    private void buildFace() {
        removeAllViews();
        mTimeView = null;
        mDateView = null;
        mAnalogView = null;

        switch (mFace) {
            case ClockFaceContract.FACE_INLINE:
                addTimeView("h:mm", "HH:mm", 82, Typeface.create("sans-serif-light", Typeface.NORMAL));
                addDateView(16, 0.02f);
                break;
            case ClockFaceContract.FACE_SERIF:
                addDateView(15, 0.12f);
                addTimeView("h:mm", "HH:mm", 88, Typeface.create("serif", Typeface.NORMAL));
                break;
            case ClockFaceContract.FACE_OUTLINE:
                addTimeView("h:mm", "HH:mm", 86, Typeface.create("sans-serif-thin", Typeface.NORMAL));
                addDateView(15, 0.08f);
                break;
            case ClockFaceContract.FACE_ANALOG:
                mAnalogView = new AnalogClockView(getContext());
                LayoutParams analogParams = new LayoutParams(dp(225), dp(225));
                analogParams.gravity = Gravity.CENTER_HORIZONTAL;
                mAnalogView.setLayoutParams(analogParams);
                addView(mAnalogView);
                addDateView(16, 0.03f);
                break;
            case ClockFaceContract.FACE_STACKED:
            default:
                addTimeView("hh\nmm", "HH\nmm", 92, Typeface.create("sans-serif-light", Typeface.NORMAL));
                addDateView(16, 0.04f);
                break;
        }
        applyStyle();
        updateTime();
    }

    private void addTimeView(String format12, String format24, int sizeSp, Typeface typeface) {
        TextClock clock = new TextClock(getContext());
        clock.setFormat12Hour(format12);
        clock.setFormat24Hour(format24);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        clock.setTypeface(typeface);
        clock.setIncludeFontPadding(false);
        clock.setGravity(Gravity.CENTER);
        clock.setTextColor(mColor);
        clock.setFontFeatureSettings("tnum");
        clock.setLineSpacing(0f, 0.9f);
        if (ClockFaceContract.FACE_OUTLINE.equals(mFace)) {
            clock.setLetterSpacing(0.04f);
        }
        clock.setShadowLayer(dp(8), 0f, dp(2), 0x66000000);
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        clock.setLayoutParams(params);
        addView(clock);
        mTimeView = clock;
    }

    private void addDateView(int sizeSp, float letterSpacing) {
        TextView date = new TextView(getContext());
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        date.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        date.setLetterSpacing(letterSpacing);
        date.setTextColor(mColor);
        date.setGravity(Gravity.CENTER);
        date.setSingleLine(true);
        date.setShadowLayer(dp(6), 0f, dp(1), 0x66000000);
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(10);
        date.setLayoutParams(params);
        date.setText(formatDate());
        addView(date);
        mDateView = date;
    }

    private void applyStyle() {
        boolean aod = mStyle == 1;
        int displayColor = aod ? Color.WHITE : mColor;
        float alpha = aod ? 0.45f : 1.0f;
        setAlpha(alpha);
        if (mTimeView != null) {
            mTimeView.setTextColor(displayColor);
            mTimeView.setShadowLayer(dp(8), 0f, dp(2), aod ? 0 : 0x66000000);
        }
        if (mDateView != null) {
            mDateView.setVisibility(aod ? View.GONE : View.VISIBLE);
            mDateView.setTextColor(displayColor);
        }
        if (mAnalogView != null) {
            mAnalogView.setClockColor(displayColor);
            mAnalogView.setDimmed(aod);
        }
    }

    private static String formatDate() {
        return new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(new Date());
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

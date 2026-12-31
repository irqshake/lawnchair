package app.lawnchair.clockface.plugin;

import android.content.Context;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import app.lawnchair.clockface.ClockFaceConfig;
import app.lawnchair.clockface.ClockFaceContract;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Programmatic lockscreen clock face used by the Motorola clock-face plugin. */
public class ClockFaceView extends LinearLayout {
    private ClockFaceConfig mConfig;
    private int mStyle = 2;
    private ClockTimeView mTimeView;
    private ClockDateView mDateView;
    private Typeface mDefaultTimeTypeface;
    private AnalogClockView mAnalogView;

    public ClockFaceView(Context context, String face) {
        this(context, new ClockFaceConfig(
                ClockFaceContract.normalize(face),
                ClockFaceContract.COLOR_DEFAULT,
                ClockFaceContract.FONT_DEFAULT,
                ClockFaceContract.DEFAULT_SCALE,
                ClockFaceContract.DEFAULT_OFFSET,
                ClockFaceContract.DEFAULT_OFFSET,
                ClockFaceContract.DEFAULT_GRADIENT_ENABLED,
                ClockFaceContract.DEFAULT_GRADIENT_START,
                ClockFaceContract.DEFAULT_GRADIENT_END,
                ClockFaceContract.DEFAULT_GRADIENT_ANGLE));
    }

    public ClockFaceView(Context context, ClockFaceConfig config) {
        super(context);
        mConfig = config != null ? config : ClockFaceConfig.defaults();
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setClipChildren(false);
        setClipToPadding(false);
        int padding = dp(8);
        setPadding(padding, padding, padding, padding);
        setMinimumWidth(dp(220));
        setMinimumHeight(dp(220));
        buildFace();
        applyPlacement();
    }

    public void setConfig(ClockFaceConfig config) {
        if (config == null) {
            return;
        }
        boolean faceChanged = mConfig == null || !mConfig.face.equals(config.face);
        mConfig = config;
        if (faceChanged) {
            buildFace();
        } else {
            applyFont();
            applyStyle();
        }
        applyPlacement();
    }

    public void setFace(String face) {
        String normalized = ClockFaceContract.normalize(face);
        if (normalized.equals(mConfig.face)) {
            return;
        }
        setConfig(new ClockFaceConfig(
                normalized,
                mConfig.color,
                mConfig.font,
                mConfig.scale,
                mConfig.offsetX,
                mConfig.offsetY,
                mConfig.gradientEnabled,
                mConfig.gradientStart,
                mConfig.gradientEnd,
                mConfig.gradientAngle));
    }

    public void setClockStyle(int style) {
        mStyle = style;
        applyStyle();
    }

    public void updateTime() {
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

    public void release() {
        removeAllViews();
        mTimeView = null;
        mDateView = null;
        mAnalogView = null;
        mDefaultTimeTypeface = null;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        setPivotX(w / 2f);
        setPivotY(h / 2f);
        applyPlacement();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        applyPlacement();
    }

    private void buildFace() {
        removeAllViews();
        mTimeView = null;
        mDateView = null;
        mAnalogView = null;
        mDefaultTimeTypeface = null;

        switch (mConfig.face) {
            case ClockFaceContract.FACE_INLINE:
                addTimeView("h:mm", "HH:mm", 82,
                        Typeface.create("sans-serif-light", Typeface.NORMAL));
                addDateView(16, 0.02f);
                break;
            case ClockFaceContract.FACE_SERIF:
                addDateView(15, 0.12f);
                addTimeView("h:mm", "HH:mm", 88, Typeface.create("serif", Typeface.NORMAL));
                break;
            case ClockFaceContract.FACE_OUTLINE:
                addTimeView("h:mm", "HH:mm", 86,
                        Typeface.create("sans-serif-thin", Typeface.NORMAL));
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
                addTimeView("hh\nmm", "HH\nmm", 92,
                        Typeface.create("sans-serif-light", Typeface.NORMAL));
                addDateView(16, 0.04f);
                break;
        }
        applyFont();
        applyStyle();
        updateTime();
    }

    private void addTimeView(String format12, String format24, int sizeSp, Typeface typeface) {
        ClockTimeView clock = new ClockTimeView(getContext());
        mDefaultTimeTypeface = typeface;
        clock.setFormat12Hour(format12);
        clock.setFormat24Hour(format24);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        clock.setTypeface(typeface);
        clock.setIncludeFontPadding(false);
        clock.setGravity(Gravity.CENTER);
        clock.setFontFeatureSettings("tnum");
        clock.setLineSpacing(0f, 0.9f);
        if (ClockFaceContract.FACE_OUTLINE.equals(mConfig.face)) {
            clock.setLetterSpacing(0.04f);
        }
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        clock.setLayoutParams(params);
        addView(clock);
        mTimeView = clock;
    }

    private void addDateView(int sizeSp, float letterSpacing) {
        ClockDateView date = new ClockDateView(getContext());
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        date.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        date.setLetterSpacing(letterSpacing);
        date.setGravity(Gravity.CENTER);
        date.setSingleLine(true);
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(10);
        date.setLayoutParams(params);
        date.setText(formatDate());
        addView(date);
        mDateView = date;
    }

    private void applyFont() {
        if (mTimeView == null) {
            return;
        }
        mTimeView.setTypeface(resolveTypeface(mConfig.font, mDefaultTimeTypeface));
    }

    private static Typeface resolveTypeface(String fontId, Typeface fallback) {
        switch (fontId) {
            case ClockFaceContract.FONT_THIN:
                return Typeface.create("sans-serif-thin", Typeface.NORMAL);
            case ClockFaceContract.FONT_LIGHT:
                return Typeface.create("sans-serif-light", Typeface.NORMAL);
            case ClockFaceContract.FONT_REGULAR:
                return Typeface.create("sans-serif", Typeface.NORMAL);
            case ClockFaceContract.FONT_MEDIUM:
                return Typeface.create("sans-serif-medium", Typeface.NORMAL);
            case ClockFaceContract.FONT_BOLD:
                return Typeface.create("sans-serif", Typeface.BOLD);
            case ClockFaceContract.FONT_BLACK:
                return Typeface.create("sans-serif-black", Typeface.NORMAL);
            case ClockFaceContract.FONT_CONDENSED:
                return Typeface.create("sans-serif-condensed", Typeface.NORMAL);
            case ClockFaceContract.FONT_CONDENSED_BOLD:
                return Typeface.create("sans-serif-condensed", Typeface.BOLD);
            case ClockFaceContract.FONT_SERIF:
                return Typeface.create("serif", Typeface.NORMAL);
            case ClockFaceContract.FONT_SERIF_BOLD:
                return Typeface.create("serif", Typeface.BOLD);
            case ClockFaceContract.FONT_SERIF_ITALIC:
                return Typeface.create("serif", Typeface.ITALIC);
            case ClockFaceContract.FONT_MONO:
                return Typeface.create("monospace", Typeface.NORMAL);
            case ClockFaceContract.FONT_CASUAL:
                return Typeface.create("casual", Typeface.NORMAL);
            case ClockFaceContract.FONT_CURSIVE:
                return Typeface.create("cursive", Typeface.NORMAL);
            case ClockFaceContract.FONT_DEFAULT:
            default:
                return fallback != null
                        ? fallback
                        : Typeface.create("sans-serif-light", Typeface.NORMAL);
        }
    }

    private void applyStyle() {
        boolean aod = mStyle == 1;
        int displayColor = aod ? Color.WHITE : mConfig.getEffectiveColor();
        boolean gradient = !aod && mConfig.gradientEnabled;
        int gradientStart = mConfig.gradientStart;
        int gradientEnd = mConfig.gradientEnd;
        int gradientAngle = mConfig.gradientAngle;
        float alpha = aod ? 0.45f : 1.0f;
        setAlpha(alpha);
        if (mTimeView != null) {
            mTimeView.setClockAppearance(
                    displayColor, gradient, gradientStart, gradientEnd, gradientAngle);
            mTimeView.setShadowLayer(dp(8), 0f, dp(2), aod ? 0 : 0x66000000);
        }
        if (mDateView != null) {
            mDateView.setVisibility(aod ? View.GONE : View.VISIBLE);
            mDateView.setClockAppearance(
                    displayColor, gradient, gradientStart, gradientEnd, gradientAngle);
            mDateView.setShadowLayer(dp(6), 0f, dp(1), aod ? 0 : 0x66000000);
        }
        if (mAnalogView != null) {
            mAnalogView.setClockAppearance(
                    displayColor, gradient, gradientStart, gradientEnd, gradientAngle);
            mAnalogView.setDimmed(aod);
        }
    }

    private void applyPlacement() {
        float scale = mConfig.scale;
        setScaleX(scale);
        setScaleY(scale);
        int screenWidth = 0;
        int screenHeight = 0;
        View root = getRootView();
        if (root != null) {
            screenWidth = root.getWidth();
            screenHeight = root.getHeight();
        }
        if (screenWidth <= 0 || screenHeight <= 0) {
            DisplayMetrics metrics = getResources().getDisplayMetrics();
            screenWidth = metrics.widthPixels;
            screenHeight = metrics.heightPixels;
        }
        setTranslationX(mConfig.offsetX * screenWidth);
        setTranslationY(mConfig.offsetY * screenHeight);
    }

    private static Shader createGradientShader(
            int width, int height, int startColor, int endColor, int angle) {
        if (width <= 0 || height <= 0) {
            return null;
        }
        double radians = Math.toRadians(angle);
        float dx = (float) Math.cos(radians);
        float dy = (float) Math.sin(radians);
        float cx = width / 2f;
        float cy = height / 2f;
        float half = Math.abs(dx) * width / 2f + Math.abs(dy) * height / 2f;
        if (half <= 0f) {
            half = 1f;
        }
        return new LinearGradient(
                cx - dx * half,
                cy - dy * half,
                cx + dx * half,
                cy + dy * half,
                startColor,
                endColor,
                Shader.TileMode.CLAMP);
    }

    private static String formatDate() {
        return new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(new Date());
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class ClockTimeView extends TextClock {
        private int mSolidColor = Color.WHITE;
        private boolean mGradientEnabled;
        private int mGradientStart = Color.WHITE;
        private int mGradientEnd = Color.WHITE;
        private int mGradientAngle = 90;

        ClockTimeView(Context context) {
            super(context);
        }

        void setClockAppearance(
                int solidColor, boolean gradientEnabled,
                int gradientStart, int gradientEnd, int gradientAngle) {
            mSolidColor = solidColor;
            mGradientEnabled = gradientEnabled;
            mGradientStart = gradientStart;
            mGradientEnd = gradientEnd;
            mGradientAngle = gradientAngle;
            updatePaint();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            updatePaint();
        }

        private void updatePaint() {
            if (mGradientEnabled) {
                getPaint().setShader(createGradientShader(
                        getWidth(), getHeight(), mGradientStart, mGradientEnd, mGradientAngle));
            } else {
                getPaint().setShader(null);
            }
            getPaint().setColor(mSolidColor);
            invalidate();
        }
    }

    private static final class ClockDateView extends TextView {
        private int mSolidColor = Color.WHITE;
        private boolean mGradientEnabled;
        private int mGradientStart = Color.WHITE;
        private int mGradientEnd = Color.WHITE;
        private int mGradientAngle = 90;

        ClockDateView(Context context) {
            super(context);
        }

        void setClockAppearance(
                int solidColor, boolean gradientEnabled,
                int gradientStart, int gradientEnd, int gradientAngle) {
            mSolidColor = solidColor;
            mGradientEnabled = gradientEnabled;
            mGradientStart = gradientStart;
            mGradientEnd = gradientEnd;
            mGradientAngle = gradientAngle;
            updatePaint();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            updatePaint();
        }

        private void updatePaint() {
            if (mGradientEnabled) {
                getPaint().setShader(createGradientShader(
                        getWidth(), getHeight(), mGradientStart, mGradientEnd, mGradientAngle));
            } else {
                getPaint().setShader(null);
            }
            getPaint().setColor(mSolidColor);
            invalidate();
        }
    }
}

package app.lawnchair.clockface.plugin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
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

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Programmatic lockscreen clock face used by the Motorola clock-face plugin. */
public class ClockFaceView extends LinearLayout {
    private static final String FONT_DIR = "/system/fonts/";
    private static final String ROBOTO_FLEX_FILE = FONT_DIR + "RobotoFlex-Regular.ttf";
    private static final String ROBOTO_FILE = FONT_DIR + "Roboto-Regular.ttf";
    private static final Map<String, Typeface> TYPEFACE_CACHE = new HashMap<>();

    private ClockFaceConfig mConfig;
    private int mStyle = 2;
    private ClockTimeView mTimeView;
    private ClockDateView mDateView;
    private Typeface mDefaultTimeTypeface;
    private float mBaseTimeTextSizeSp;
    private float mBaseDateTextSizeSp;
    private AnalogClockView mAnalogView;

    public ClockFaceView(Context context, String face) {
        this(context, new ClockFaceConfig(
                ClockFaceContract.normalize(face),
                ClockFaceContract.COLOR_DEFAULT,
                ClockFaceContract.FONT_DEFAULT,
                ClockFaceContract.DEFAULT_FONT_ELONGATION,
                ClockFaceContract.DEFAULT_SCALE,
                ClockFaceContract.DEFAULT_OFFSET,
                ClockFaceContract.DEFAULT_OFFSET,
                ClockFaceContract.DEFAULT_GRADIENT_ENABLED,
                ClockFaceContract.DEFAULT_GRADIENT_START,
                ClockFaceContract.DEFAULT_GRADIENT_END,
                ClockFaceContract.DEFAULT_GRADIENT_ANGLE,
                ClockFaceContract.DEFAULT_SHOW_DATE,
                ClockFaceContract.DEFAULT_DATE_SCALE,
                ClockFaceContract.DEFAULT_DATE_OFFSET,
                ClockFaceContract.DEFAULT_DATE_OFFSET));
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
                mConfig.fontElongation,
                mConfig.scale,
                mConfig.offsetX,
                mConfig.offsetY,
                mConfig.gradientEnabled,
                mConfig.gradientStart,
                mConfig.gradientEnd,
                mConfig.gradientAngle,
                mConfig.showDate,
                mConfig.dateScale,
                mConfig.dateOffsetX,
                mConfig.dateOffsetY));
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
        mBaseTimeTextSizeSp = 0f;
        mBaseDateTextSizeSp = 0f;

        switch (mConfig.face) {
            case ClockFaceContract.FACE_INLINE:
                addDateView(16, 0.02f);
                addTimeView("h:mm", "HH:mm", 82, robotoFlex(300, 100, false));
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
                addDateView(16, 0.04f);
                addTimeView("hh\nmm", "HH\nmm", 92, robotoFlex(300, 100, false));
                break;
        }
        applyFont();
        applyStyle();
        updateTime();
    }

    private void addTimeView(String format12, String format24, int sizeSp, Typeface typeface) {
        ClockTimeView clock = new ClockTimeView(getContext());
        mDefaultTimeTypeface = typeface;
        mBaseTimeTextSizeSp = sizeSp;
        clock.setFormat12Hour(format12);
        clock.setFormat24Hour(format24);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        clock.setTypeface(typeface);
        clock.setIncludeFontPadding(false);
        clock.setGravity(Gravity.CENTER);
        clock.setFontFeatureSettings("tnum");
        clock.setLineSpacing(0f, 0.9f);
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        clock.setLayoutParams(params);
        addView(clock);
        mTimeView = clock;
    }

    private void addDateView(int sizeSp, float letterSpacing) {
        ClockDateView date = new ClockDateView(getContext());
        mBaseDateTextSizeSp = sizeSp;
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp * mConfig.dateScale);
        date.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        date.setLetterSpacing(letterSpacing);
        date.setGravity(Gravity.CENTER);
        date.setSingleLine(true);
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        if (getChildCount() == 0) {
            params.bottomMargin = dp(10);
        } else {
            params.topMargin = dp(10);
        }
        date.setLayoutParams(params);
        date.setText(formatDate());
        addView(date);
        mDateView = date;
    }

    private void applyFont() {
        if (mDateView != null && mBaseDateTextSizeSp > 0f) {
            mDateView.setTextSize(
                    TypedValue.COMPLEX_UNIT_SP, mBaseDateTextSizeSp * mConfig.dateScale);
        }
        if (mTimeView == null) {
            return;
        }
        if (ClockFaceContract.FONT_ELONGATED.equals(mConfig.font)) {
            applyElongatedFont();
            return;
        }
        mTimeView.setTightStacked(false);
        mTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, mBaseTimeTextSizeSp);
        mTimeView.setTextScaleX(1f);
        mTimeView.setLetterSpacing(0f);
        mTimeView.setCustomColon(false);
        Typeface typeface = resolveTypeface(mConfig.font, mDefaultTimeTypeface);
        if (typeface != null) {
            mTimeView.setTypeface(typeface);
        }
    }

    /**
     * Elongated renders with Roboto Flex's width/optical-size axes so glyphs get taller and
     * narrower without thickening horizontal strokes. The text size then grows with elongation
     * while being clamped to the screen width/height so every clock face stays inside its host.
     */
    private void applyElongatedFont() {
        float elongation = ClockFaceContract.clampFontElongation(mConfig.fontElongation);
        int width = Math.round(Math.max(25f, Math.min(100f, 100f / elongation)));
        int opsz = Math.round(14f + (elongation - 1f) / 3f * 130f);
        Typeface typeface = variableRobotoFlex(400, width, false, opsz);
        boolean variable = typeface != null;
        if (!variable) {
            typeface = mDefaultTimeTypeface != null
                    ? mDefaultTimeTypeface
                    : robotoFlex(400, 100, false);
        }
        if (typeface == null) {
            typeface = Typeface.DEFAULT;
        }
        float scaleX = variable ? 1f : 1f / elongation;
        mTimeView.setTypeface(typeface);
        mTimeView.setTextScaleX(scaleX);
        mTimeView.setLetterSpacing(0f);
        mTimeView.setCustomColon(true);

        boolean stacked = ClockFaceContract.FACE_STACKED.equals(mConfig.face);
        double factor = variable
                ? Math.pow(elongation, 1.25) * (stacked ? 0.42 : 1.0)
                : elongation * (stacked ? 0.42 : 1.0);
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        float scaledDensity = metrics.scaledDensity;
        float desiredPx = (float) (mBaseTimeTextSizeSp * scaledDensity * factor);

        String sample = elongatedSample(stacked);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(typeface);
        paint.setTextScaleX(scaleX);
        paint.setTextSize(100f);
        float widthAt100 = paint.measureText(sample);
        float maxWidthPx = metrics.widthPixels * (stacked ? 0.72f : 0.88f);
        float maxSizePx = widthAt100 > 0f ? maxWidthPx / widthAt100 * 100f : desiredPx;
        Rect glyphBounds = new Rect();
        paint.getTextBounds(sample, 0, sample.length(), glyphBounds);
        if (glyphBounds.height() > 0) {
            float maxGlyphHeightPx = metrics.heightPixels * 0.42f;
            if (stacked) {
                maxGlyphHeightPx /= 2.05f;
            }
            maxSizePx = Math.min(maxSizePx,
                    maxGlyphHeightPx / glyphBounds.height() * 100f);
        }
        float sizePx = Math.min(desiredPx, maxSizePx);
        mTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizePx / scaledDensity);
        mTimeView.setTightStacked(stacked);
    }

    private String elongatedSample(boolean stacked) {
        // Tabular digits keep every time the same width; measure the widest format
        // (5 glyphs for 12h/24h time, 2 digits per line for stacked) so changing
        // hours later can never push the clock outside its host.
        return stacked ? "08" : "08:13";
    }

    private static Typeface resolveTypeface(String fontId, Typeface fallback) {
        switch (fontId) {
            case ClockFaceContract.FONT_THIN:
                return robotoFlex(100, 100, false);
            case ClockFaceContract.FONT_LIGHT:
                return robotoFlex(300, 100, false);
            case ClockFaceContract.FONT_REGULAR:
                return robotoFlex(400, 100, false);
            case ClockFaceContract.FONT_MEDIUM:
                return robotoFlex(500, 100, false);
            case ClockFaceContract.FONT_BOLD:
                return robotoFlex(700, 100, false);
            case ClockFaceContract.FONT_BLACK:
                return robotoFlex(900, 100, false);
            case ClockFaceContract.FONT_CONDENSED:
                return robotoFlex(400, 75, false);
            case ClockFaceContract.FONT_CONDENSED_BOLD:
                return robotoFlex(700, 75, false);
            case ClockFaceContract.FONT_SERIF:
                return systemFile("NotoSerif-Regular.ttf", "serif", Typeface.NORMAL);
            case ClockFaceContract.FONT_SERIF_BOLD:
                return systemFile("NotoSerif-Bold.ttf", "serif", Typeface.BOLD);
            case ClockFaceContract.FONT_SERIF_ITALIC:
                return systemFile("NotoSerif-Italic.ttf", "serif", Typeface.ITALIC);
            case ClockFaceContract.FONT_MONO:
                return systemFile("DroidSansMono.ttf", "monospace", Typeface.NORMAL);
            case ClockFaceContract.FONT_CASUAL:
                return systemFile("ComingSoon.ttf", "casual", Typeface.NORMAL);
            case ClockFaceContract.FONT_CURSIVE:
                return systemFile("DancingScript-Regular.ttf", "cursive", Typeface.NORMAL);
            case ClockFaceContract.FONT_DEFAULT:
            default:
                return fallback != null ? fallback : robotoFlex(300, 100, false);
        }
    }

    private static Typeface robotoFlex(int weight, int width, boolean italic) {
        Typeface typeface = variableRobotoFlex(weight, width, italic, 0);
        if (typeface != null) {
            return typeface;
        }
        typeface = typefaceForFamily("sans-serif", weight, italic);
        String key = "rf:" + weight + ":" + width + ":" + (italic ? "i" : "n") + ":0";
        cacheTypeface(key, typeface);
        return typeface;
    }

    private static Typeface variableRobotoFlex(int weight, int width, boolean italic, int opsz) {
        String key = "rf:" + weight + ":" + width + ":" + (italic ? "i" : "n") + ":" + opsz;
        synchronized (TYPEFACE_CACHE) {
            Typeface cached = TYPEFACE_CACHE.get(key);
            if (cached != null) {
                return cached;
            }
        }
        String settings = "'wght' " + weight + ", 'wdth' " + width
                + (italic ? ", 'slnt' -10" : "");
        Typeface typeface = null;
        if (opsz > 0) {
            String sized = settings + ", 'opsz' " + opsz;
            typeface = variableFontFile(ROBOTO_FLEX_FILE, sized);
            if (typeface == null) {
                typeface = variableFontFile(ROBOTO_FILE, sized);
            }
        }
        if (typeface == null) {
            typeface = variableFontFile(ROBOTO_FLEX_FILE, settings);
        }
        if (typeface == null) {
            typeface = variableFontFile(ROBOTO_FILE, settings);
        }
        if (typeface != null) {
            cacheTypeface(key, typeface);
        }
        return typeface;
    }

    private static Typeface variableFontFile(String path, String settings) {
        File file = new File(path);
        if (!file.isFile()) {
            return null;
        }
        try {
            return new Typeface.Builder(file)
                    .setFontVariationSettings(settings)
                    .build();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Typeface typefaceForFamily(String family, int weight, boolean italic) {
        try {
            String alias = family;
            if ("sans-serif".equals(family)) {
                if (weight <= 100) {
                    alias = "sans-serif-thin";
                } else if (weight <= 300) {
                    alias = "sans-serif-light";
                } else if (weight >= 500 && weight < 700) {
                    alias = "sans-serif-medium";
                } else if (weight >= 900) {
                    alias = "sans-serif-black";
                }
            }
            int style = italic ? Typeface.ITALIC
                    : (weight >= 700 ? Typeface.BOLD : Typeface.NORMAL);
            return Typeface.create(alias, style);
        } catch (Throwable ignored) {
            return Typeface.DEFAULT;
        }
    }

    private static Typeface systemFile(String fileName, String fallbackFamily, int style) {
        String key = "sys:" + fileName + ":" + style;
        synchronized (TYPEFACE_CACHE) {
            Typeface cached = TYPEFACE_CACHE.get(key);
            if (cached != null) {
                return cached;
            }
        }
        Typeface typeface = null;
        File file = new File(FONT_DIR + fileName);
        if (file.isFile()) {
            try {
                typeface = Typeface.createFromFile(file);
            } catch (Throwable ignored) {
            }
        }
        if (typeface == null) {
            try {
                typeface = Typeface.create(fallbackFamily, style);
            } catch (Throwable ignored) {
            }
        }
        if (typeface == null) {
            return Typeface.DEFAULT;
        }
        cacheTypeface(key, typeface);
        return typeface;
    }

    private static void cacheTypeface(String key, Typeface typeface) {
        synchronized (TYPEFACE_CACHE) {
            if (TYPEFACE_CACHE.size() >= 96) {
                TYPEFACE_CACHE.clear();
            }
            TYPEFACE_CACHE.put(key, typeface);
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
            mDateView.setVisibility(aod || !mConfig.showDate ? View.GONE : View.VISIBLE);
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
        if (mDateView != null) {
            float scaleDivisor = Math.max(0.01f, scale);
            mDateView.setTranslationX(mConfig.dateOffsetX * screenWidth / scaleDivisor);
            mDateView.setTranslationY(mConfig.dateOffsetY * screenHeight / scaleDivisor);
        }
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
        private boolean mCustomColon;
        private boolean mTightStacked;
        private final Rect mGlyphBounds = new Rect();

        ClockTimeView(Context context) {
            super(context);
        }

        void setCustomColon(boolean enabled) {
            if (mCustomColon != enabled) {
                mCustomColon = enabled;
                invalidate();
            }
        }

        void setTightStacked(boolean enabled) {
            if (mTightStacked != enabled) {
                mTightStacked = enabled;
                requestLayout();
                invalidate();
            }
        }

        private float getTightStackedGap(Paint paint) {
            paint.getTextBounds("0", 0, 1, mGlyphBounds);
            return Math.max(1f, mGlyphBounds.height() * 0.08f);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            if (!mTightStacked) {
                return;
            }
            CharSequence value = getText();
            if (value == null || value.toString().indexOf('\n') < 0) {
                return;
            }
            Paint paint = getPaint();
            paint.getTextBounds("0", 0, 1, mGlyphBounds);
            float glyphHeight = mGlyphBounds.height();
            float contentHeight = glyphHeight * 2f + getTightStackedGap(paint)
                    + getCompoundPaddingTop() + getCompoundPaddingBottom();
            int height = resolveSize(Math.round(contentHeight), heightMeasureSpec);
            setMeasuredDimension(getMeasuredWidth(), height);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (mTightStacked) {
                CharSequence value = getText();
                String text = value != null ? value.toString() : "";
                int lineBreak = text.indexOf('\n');
                if (lineBreak >= 0) {
                    String firstLine = text.substring(0, lineBreak).trim();
                    String secondLine = text.substring(lineBreak + 1).trim();
                    Paint paint = getPaint();
                    paint.getTextBounds("0", 0, 1, mGlyphBounds);
                    float glyphHeight = mGlyphBounds.height();
                    float gap = getTightStackedGap(paint);
                    float contentHeight = glyphHeight * 2f + gap;
                    float contentTop = getCompoundPaddingTop()
                            + (getHeight() - getCompoundPaddingTop()
                                    - getCompoundPaddingBottom() - contentHeight) / 2f;
                    float firstBaseline = contentTop - mGlyphBounds.top;
                    float secondBaseline = firstBaseline + glyphHeight + gap;
                    float availableWidth = getWidth() - getCompoundPaddingLeft()
                            - getCompoundPaddingRight();
                    float firstX = getCompoundPaddingLeft()
                            + (availableWidth - paint.measureText(firstLine)) / 2f;
                    float secondX = getCompoundPaddingLeft()
                            + (availableWidth - paint.measureText(secondLine)) / 2f;
                    canvas.drawText(firstLine, firstX, firstBaseline, paint);
                    canvas.drawText(secondLine, secondX, secondBaseline, paint);
                    return;
                }
            }
            if (!mCustomColon) {
                super.onDraw(canvas);
                return;
            }
            CharSequence textValue = getText();
            String text = textValue != null ? textValue.toString() : "";
            int colon = text.indexOf(':');
            if (colon < 0) {
                super.onDraw(canvas);
                return;
            }
            // Roboto Flex's colon glyph sits too low on the ultra-tall condensed axis.
            // Draw the digits normally and place the colon dots symmetrically around
            // the vertical center of the digits, like the reference clock.
            Paint paint = getPaint();
            String hours = text.substring(0, colon);
            String minutes = text.substring(colon + 1);
            float fullWidth = paint.measureText(text);
            float hoursWidth = paint.measureText(hours);
            float colonWidth = paint.measureText(":");
            float availableWidth = getWidth() - getPaddingLeft() - getPaddingRight();
            float startX = getPaddingLeft() + (availableWidth - fullWidth) / 2f;
            float baseline = getBaseline();
            if (baseline <= 0f) {
                Paint.FontMetrics metrics = paint.getFontMetrics();
                baseline = (getHeight() - (metrics.descent - metrics.ascent)) / 2f
                        - metrics.ascent;
            }
            canvas.drawText(hours, startX, baseline, paint);
            canvas.drawText(minutes, startX + hoursWidth + colonWidth, baseline, paint);

            paint.getTextBounds("0", 0, 1, mGlyphBounds);
            float digitTop = baseline + mGlyphBounds.top;
            float digitBottom = baseline + mGlyphBounds.bottom;
            float digitHeight = digitBottom - digitTop;
            float centerX = startX + hoursWidth + colonWidth / 2f;
            float centerY = (digitTop + digitBottom) / 2f;
            float radius = digitHeight * 0.04f;
            float offsetY = digitHeight * 0.2f;
            canvas.drawCircle(centerX, centerY - offsetY, radius, paint);
            canvas.drawCircle(centerX, centerY + offsetY, radius, paint);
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
            setTextColor(mSolidColor);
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
            setTextColor(mSolidColor);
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

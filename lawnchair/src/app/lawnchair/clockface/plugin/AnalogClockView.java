package app.lawnchair.clockface.plugin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Calendar;

/** Small self-ticking analog clock face drawn with framework canvas APIs only. */
final class AnalogClockView extends View {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mOval = new RectF();
    private final Calendar mCalendar = Calendar.getInstance();
    private int mColor = 0xFFFFFFFF;
    private boolean mGradientEnabled;
    private int mGradientStart = Color.WHITE;
    private int mGradientEnd = 0xFF80D8FF;
    private int mGradientAngle = 90;
    private Shader mShader;
    private boolean mDimmed;

    private final Runnable mTicker = new Runnable() {
        @Override
        public void run() {
            invalidate();
            long delay = 1000L - (SystemClock.uptimeMillis() % 1000L);
            postDelayed(this, delay);
        }
    };

    AnalogClockView(Context context) {
        super(context);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeCap(Paint.Cap.ROUND);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    void setClockAppearance(
            int solidColor, boolean gradientEnabled,
            int gradientStart, int gradientEnd, int gradientAngle) {
        mColor = solidColor;
        mGradientEnabled = gradientEnabled;
        mGradientStart = gradientStart;
        mGradientEnd = gradientEnd;
        mGradientAngle = gradientAngle;
        updateShader();
        invalidate();
    }

    void setDimmed(boolean dimmed) {
        mDimmed = dimmed;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateShader();
    }

    private void updateShader() {
        if (!mGradientEnabled || getWidth() <= 0 || getHeight() <= 0) {
            mShader = null;
            return;
        }
        double radians = Math.toRadians(mGradientAngle);
        float dx = (float) Math.cos(radians);
        float dy = (float) Math.sin(radians);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float half = Math.abs(dx) * getWidth() / 2f + Math.abs(dy) * getHeight() / 2f;
        if (half <= 0f) {
            half = 1f;
        }
        mShader = new LinearGradient(
                cx - dx * half,
                cy - dy * half,
                cx + dx * half,
                cy + dy * half,
                mGradientStart,
                mGradientEnd,
                Shader.TileMode.CLAMP);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(mTicker);
        post(mTicker);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(mTicker);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        float cx = width / 2f;
        float cy = height / 2f;
        float radius = Math.min(width, height) / 2f - dp(6);

        int color = mColor;
        boolean useGradient = mGradientEnabled && mShader != null;
        mPaint.setShader(useGradient ? mShader : null);
        mPaint.setColor(color);
        mPaint.setAlpha(mDimmed ? 150 : 235);

        // Outer ring.
        mPaint.setStrokeWidth(dp(2.5f));
        canvas.drawCircle(cx, cy, radius, mPaint);

        // Hour markers.
        for (int i = 0; i < 12; i++) {
            float angle = (float) Math.toRadians(i * 30 - 90);
            float inner = radius - (i % 3 == 0 ? dp(18) : dp(12));
            float outer = radius - dp(5);
            float startX = cx + (float) Math.cos(angle) * inner;
            float startY = cy + (float) Math.sin(angle) * inner;
            float endX = cx + (float) Math.cos(angle) * outer;
            float endY = cy + (float) Math.sin(angle) * outer;
            mPaint.setStrokeWidth(i % 3 == 0 ? dp(3.5f) : dp(2f));
            canvas.drawLine(startX, startY, endX, endY, mPaint);
        }

        mCalendar.setTimeInMillis(System.currentTimeMillis());
        float seconds = mCalendar.get(Calendar.SECOND)
                + mCalendar.get(Calendar.MILLISECOND) / 1000f;
        float minutes = mCalendar.get(Calendar.MINUTE) + seconds / 60f;
        float hours = (mCalendar.get(Calendar.HOUR) % 12) + minutes / 60f;

        // Hour hand.
        mPaint.setStrokeWidth(dp(7f));
        drawHand(canvas, cx, cy, radius * 0.48f, hours / 12f * 360f - 90f);
        // Minute hand.
        mPaint.setStrokeWidth(dp(4.5f));
        drawHand(canvas, cx, cy, radius * 0.70f, minutes / 60f * 360f - 90f);
        // Second hand.
        mPaint.setStrokeWidth(dp(2f));
        int accentSource = useGradient ? mGradientEnd : color;
        mPaint.setShader(null);
        mPaint.setColor(blendWithWhite(accentSource, 0.35f));
        drawHand(canvas, cx, cy, radius * 0.76f, seconds / 60f * 360f - 90f);

        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setShader(useGradient ? mShader : null);
        mPaint.setColor(color);
        canvas.drawCircle(cx, cy, dp(5f), mPaint);
        mPaint.setStyle(Paint.Style.STROKE);
    }

    private static int blendWithWhite(int color, float amount) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        r = Math.round(r + (255 - r) * amount);
        g = Math.round(g + (255 - g) * amount);
        b = Math.round(b + (255 - b) * amount);
        return Color.rgb(r, g, b);
    }

    private void drawHand(Canvas canvas, float cx, float cy, float length, float degrees) {
        double radians = Math.toRadians(degrees);
        float x = cx + (float) Math.cos(radians) * length;
        float y = cy + (float) Math.sin(radians) * length;
        double tailAngle = radians + Math.PI;
        float tailX = cx + (float) Math.cos(tailAngle) * dp(10f);
        float tailY = cy + (float) Math.sin(tailAngle) * dp(10f);
        canvas.drawLine(tailX, tailY, x, y, mPaint);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}

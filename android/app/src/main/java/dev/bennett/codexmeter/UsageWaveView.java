package dev.bennett.codexmeter;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;
import androidx.appcompat.content.res.AppCompatResources;

/** Animated percentage fill used by the Figma usage-counter cards. */
public final class UsageWaveView extends View {
    private static final long NORMAL_WAVE_DURATION_MS = 2400L;
    private static final long WARNING_WAVE_DURATION_MS = 950L;
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint resetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint percentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path fillPath = new Path();
    private ValueAnimator animator;
    private Drawable icon;
    private String title = "";
    private String amount = "";
    private String resetLine = "";
    private String pace = "";
    private int percent;
    private String displayMode = UsageDisplay.MODE_USED;
    private boolean warning;
    private boolean reduceMotion;
    private float phase;
    private float phaseOffset;

    public UsageWaveView(Context context) {
        this(context, null);
    }

    public UsageWaveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        titlePaint.setTypeface(Typeface.create("sec", Typeface.BOLD));
        resetPaint.setTypeface(Typeface.create("sec", Typeface.NORMAL));
        pacePaint.setTypeface(Typeface.create("sec", Typeface.BOLD));
        percentPaint.setTypeface(Typeface.create("sec", Typeface.BOLD));
        percentPaint.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setUsage(String label, String spendLine, String reset, String paceEstimate,
            int usedPercent, int iconRes, boolean invertedWave, boolean acceleratedWarning) {
        setUsage(label, spendLine, reset, paceEstimate, usedPercent, UsageDisplay.MODE_USED,
                iconRes, invertedWave, acceleratedWarning);
    }

    public void setUsage(String label, String spendLine, String reset, String paceEstimate,
            int displayedPercent, String mode, int iconRes, boolean invertedWave,
            boolean acceleratedWarning) {
        title = CursorSpendText.title(label);
        amount = spendLine == null ? "" : spendLine;
        displayMode = UsageDisplay.normalize(mode);
        percent = Math.max(0, Math.min(100, displayedPercent));
        pace = paceEstimate == null ? "" : paceEstimate;
        warning = acceleratedWarning || UsageDisplay.toneForDisplayed(percent, displayMode) >= 2;
        if (animator != null) {
            animator.setDuration(warning ? WARNING_WAVE_DURATION_MS : NORMAL_WAVE_DURATION_MS);
        }
        phaseOffset = invertedWave ? (float) Math.PI : 0f;
        resetLine = CursorSpendText.singleReset(reset);
        icon = AppCompatResources.getDrawable(getContext(), iconRes);
        String description = title + (amount.isEmpty() ? "" : ", " + amount)
                + ", " + percent + " percent " + UsageDisplay.suffix(displayMode) + ". " + resetLine;
        if (!pace.isEmpty()) description += ". " + pace.replace("Est.", "Estimated");
        if (warning) description += ". Accelerated usage warning";
        setContentDescription(description);
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        reduceMotion = ReducedMotion.isRequested(getContext());
        if (reduceMotion) return;
        animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        animator.setDuration(warning ? WARNING_WAVE_DURATION_MS : NORMAL_WAVE_DURATION_MS);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(animation -> {
            phase = (Float) animation.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                // An infinite animator only ends when the system zeroes the animator scale
                // mid-run (or on detach); settle to the flat fill instead of a frozen wave.
                reduceMotion = true;
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        boolean dark = Ui.isDark(getContext());
        if (warning) {
            trackPaint.setColor(Ui.warningTrack(getContext(), dark));
            canvas.drawRect(0f, 0f, getWidth(), getHeight(), trackPaint);
        }
        float edge = getWidth() * percent / 100f;
        fillPath.reset();
        fillPath.moveTo(0, 0);
        fillPath.lineTo(edge, 0);
        if (reduceMotion) {
            fillPath.lineTo(edge, getHeight());
        } else {
            float amplitude = (warning ? 10f : 8f) * density;
            int steps = warning ? 36 : 28;
            for (int i = 1; i <= steps; i++) {
                float y = getHeight() * i / (float) steps;
                float envelope = (float) Math.sin(Math.PI * y / getHeight());
                float angle = (float) ((warning ? Math.PI * 4 : Math.PI * 2)
                        * y / getHeight() + phase + phaseOffset);
                float wave = (float) Math.sin(angle);
                float x = edge + amplitude * envelope * wave;
                fillPath.lineTo(x, y);
            }
        }
        fillPath.lineTo(0, getHeight());
        fillPath.close();
        fillPaint.setColor(CursorSpendText.displayColorInt(percent, displayMode));
        canvas.drawPath(fillPath, fillPaint);

        int foreground = warning ? (dark ? 0xFFFFFFFF : 0xFF000000) : Ui.mainText(dark);
        titlePaint.setColor(foreground);
        titlePaint.setTextSize(18f * density);
        resetPaint.setColor(foreground);
        resetPaint.setTextSize(13f * density);
        pacePaint.setColor(foreground);
        pacePaint.setTextSize(12.5f * density);
        float textRight = getWidth() - 96f * density;
        canvas.save();
        canvas.clipRect(12f * density, 0f, textRight, getHeight());
        canvas.drawText(ellipsize(title, titlePaint, textRight - 12f * density),
                12f * density, 28f * density, titlePaint);
        float next = 48f * density;
        if (!amount.isEmpty()) {
            resetPaint.setTextSize(13f * density);
            canvas.drawText(amount, 12f * density, next, resetPaint);
            next = 68f * density;
        }
        if (!resetLine.isEmpty()) {
            canvas.drawText(resetLine, 12f * density, Math.max(next, 86f * density), resetPaint);
        }
        if (!pace.isEmpty()) {
            canvas.drawText("· " + pace, 12f * density, getHeight() - 8f * density, pacePaint);
        }
        canvas.restore();
        float rightCenter = getWidth() - 48f * density;
        if (icon != null) {
            int size = Math.round(36f * density);
            int left = Math.round(rightCenter - size / 2f);
            int top = Math.round(13f * density);
            icon.setBounds(left, top, left + size, top + size);
            icon.setTint(foreground);
            icon.draw(canvas);
        }
        percentPaint.setColor(foreground);
        percentPaint.setTextSize(22f * density);
        canvas.drawText(percent + "%", rightCenter, 78f * density, percentPaint);
        percentPaint.setTextSize(11f * density);
        canvas.drawText(UsageDisplay.suffix(displayMode), rightCenter, 94f * density, percentPaint);
        percentPaint.setTextSize(22f * density);
    }

    private static String ellipsize(String text, Paint paint, float maxWidth) {
        if (text == null) return "";
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text;
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return end <= 0 ? ellipsis : text.substring(0, end) + ellipsis;
    }
}

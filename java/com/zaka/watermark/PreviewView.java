package com.zaka.watermark;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** 预览视图：显示图片 + 可拖动水印（主水印和自定义水印各自独立拖动） */
public class PreviewView extends View {

    public interface OnPositionChanged {
        void onPositionChanged(int block, float xRatio, float yRatio);
    }

    public static final int BLOCK_MAIN = 0;
    public static final int BLOCK_CUSTOM = 1;

    private Bitmap bitmap;
    private WatermarkConfig config = new WatermarkConfig();
    private String timeText = "";
    private OnPositionChanged listener;

    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ghostPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF boxView = new RectF();
    private final RectF boxMain = new RectF();
    private final RectF boxCustom = new RectF();

    private float scale = 1f;
    private float offsetX = 0f;
    private float offsetY = 0f;
    private boolean dragging = false;
    private int activeBlock = BLOCK_MAIN;
    private float lastTouchX, lastTouchY;

    public PreviewView(Context c) {
        super(c);
        init();
    }

    public PreviewView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        framePaint.setStyle(Paint.Style.STROKE);
        framePaint.setStrokeWidth(dp(1f));
        framePaint.setColor(0xFF2A3140);
        framePaint.setPathEffect(new DashPathEffect(new float[]{dp(6f), dp(6f)}, 0f));
        hintPaint.setColor(0xFF5B6478);
        hintPaint.setTextSize(dp(12f));
        hintPaint.setTextAlign(Paint.Align.CENTER);
        ghostPaint.setStyle(Paint.Style.STROKE);
        ghostPaint.setStrokeWidth(dp(1f));
        ghostPaint.setColor(0x66FFFFFF);
        ghostPaint.setPathEffect(new DashPathEffect(new float[]{dp(5f), dp(5f)}, 0f));
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    public void setBitmap(Bitmap bm) {
        this.bitmap = bm;
        invalidate();
    }

    public void setConfig(WatermarkConfig cfg) {
        this.config = cfg;
        invalidate();
    }

    public void setTimeText(String t) {
        this.timeText = t == null ? "" : t;
        invalidate();
    }

    public void setOnPositionChanged(OnPositionChanged l) {
        this.listener = l;
    }

    public RectF getBoxView() {
        return boxView;
    }

    /** 让某个块成为拖动目标（点按钮切到自定义水印时用） */
    public void focusBlock(int block) {
        activeBlock = block;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int vw = getWidth();
        int vh = getHeight();

        if (bitmap == null || bitmap.isRecycled()) {
            canvas.drawRoundRect(new RectF(dp(2f), dp(2f), vw - dp(2f), vh - dp(2f)),
                    dp(12f), dp(12f), framePaint);
            canvas.drawText("选几张图片，水印会显示在这里", vw / 2f, vh / 2f - dp(8f), hintPaint);
            canvas.drawText("两个水印都能用手指拖着走", vw / 2f, vh / 2f + dp(12f), hintPaint);
            boxView.setEmpty();
            boxMain.setEmpty();
            boxCustom.setEmpty();
            return;
        }

        float imgW = bitmap.getWidth();
        float imgH = bitmap.getHeight();
        scale = Math.min(vw / imgW, vh / imgH);
        offsetX = (vw - imgW * scale) / 2f;
        offsetY = (vh - imgH * scale) / 2f;

        int save = canvas.save();
        canvas.translate(offsetX, offsetY);
        canvas.scale(scale, scale);
        canvas.clipRect(0, 0, imgW, imgH);
        canvas.drawBitmap(bitmap, 0, 0, null);
        WatermarkRenderer.draw(canvas, imgW, imgH, config, timeText, config.startTime);
        canvas.restoreToCount(save);

        // 图片边框
        framePaint.setPathEffect(null);
        framePaint.setColor(0xFF2A3140);
        canvas.drawRect(offsetX, offsetY, offsetX + imgW * scale, offsetY + imgH * scale, framePaint);
        framePaint.setPathEffect(new DashPathEffect(new float[]{dp(6f), dp(6f)}, 0f));

        // 命中框：拖动时显示，当前块亮色、另一个淡色
        toView(WatermarkRenderer.measure(config, timeText, imgW, imgH), boxMain, imgW, imgH);
        toView(WatermarkRenderer.measureCustom(config, imgW, imgH), boxCustom, imgW, imgH);
        RectF active = boxView(activeBlock);
        if (!boxCustom.isEmpty() && activeBlock == BLOCK_MAIN) {
            canvas.drawRoundRect(boxCustom, dp(4f), dp(4f), ghostPaint);
        } else if (!boxMain.isEmpty() && activeBlock == BLOCK_CUSTOM) {
            canvas.drawRoundRect(boxMain, dp(4f), dp(4f), ghostPaint);
        }
        if (dragging && !active.isEmpty()) {
            framePaint.setColor(0xFF4F8CFF);
            canvas.drawRoundRect(active, dp(4f), dp(4f), framePaint);
            framePaint.setColor(0xFF2A3140);
        }
        boxView.set(active);
    }

    private RectF boxView(int block) {
        return block == BLOCK_CUSTOM ? boxCustom : boxMain;
    }

    /** 图片坐标 → 视图坐标 */
    private void toView(RectF src, RectF dst, float imgW, float imgH) {
        if (src.isEmpty()) {
            dst.setEmpty();
            return;
        }
        dst.set(offsetX + src.left * scale, offsetY + src.top * scale,
                offsetX + src.right * scale, offsetY + src.bottom * scale);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (bitmap == null || bitmap.isRecycled()) {
            return false;
        }
        float x = e.getX();
        float y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                activeBlock = pickBlock(x, y);
                RectF hit = new RectF(boxView(activeBlock));
                hit.inset(-dp(18f), -dp(18f));
                if (!hit.contains(x, y)) {
                    // 点哪儿就把当前水印移到哪儿
                    moveTo(x, y);
                }
                dragging = true;
                lastTouchX = x;
                lastTouchY = y;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (dragging) {
                    float dx = x - lastTouchX;
                    float dy = y - lastTouchY;
                    lastTouchX = x;
                    lastTouchY = y;
                    moveBy(dx, dy);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                dragging = false;
                invalidate();
                if (listener != null && config != null) {
                    listener.onPositionChanged(activeBlock,
                            activeBlock == BLOCK_CUSTOM ? config.customX : config.xRatio,
                            activeBlock == BLOCK_CUSTOM ? config.customY : config.yRatio);
                }
                return true;
            }
            default:
                return true;
        }
    }

    /** 选中离手指最近的块（不在任何块里时也这么判断，手感更顺） */
    private int pickBlock(float x, float y) {
        boolean hasMain = !boxMain.isEmpty();
        boolean hasCustom = !boxCustom.isEmpty();
        if (!hasCustom) {
            return BLOCK_MAIN;
        }
        if (!hasMain) {
            return BLOCK_CUSTOM;
        }
        RectF hitMain = new RectF(boxMain);
        hitMain.inset(-dp(14f), -dp(14f));
        if (hitMain.contains(x, y)) {
            return BLOCK_MAIN;
        }
        RectF hitCustom = new RectF(boxCustom);
        hitCustom.inset(-dp(14f), -dp(14f));
        if (hitCustom.contains(x, y)) {
            return BLOCK_CUSTOM;
        }
        float dm = dist2(x, y, boxMain.centerX(), boxMain.centerY());
        float dc = dist2(x, y, boxCustom.centerX(), boxCustom.centerY());
        return dc < dm ? BLOCK_CUSTOM : BLOCK_MAIN;
    }

    private float dist2(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private void moveTo(float vx, float vy) {
        if (bitmap == null) {
            return;
        }
        float imgW = bitmap.getWidth();
        float imgH = bitmap.getHeight();
        float ix = (vx - offsetX) / scale;
        float iy = (vy - offsetY) / scale;
        setRatio(activeBlock, clamp01(ix / imgW), clamp01(iy / imgH));
        invalidate();
    }

    private void moveBy(float dxView, float dyView) {
        if (bitmap == null || scale <= 0f) {
            return;
        }
        float imgW = bitmap.getWidth();
        float imgH = bitmap.getHeight();
        if (activeBlock == BLOCK_CUSTOM) {
            setRatio(BLOCK_CUSTOM,
                    clamp01(config.customX + dxView / (scale * imgW)),
                    clamp01(config.customY + dyView / (scale * imgH)));
        } else {
            setRatio(BLOCK_MAIN,
                    clamp01(config.xRatio + dxView / (scale * imgW)),
                    clamp01(config.yRatio + dyView / (scale * imgH)));
        }
        invalidate();
    }

    private void setRatio(int block, float x, float y) {
        if (block == BLOCK_CUSTOM) {
            config.customX = x;
            config.customY = y;
        } else {
            config.xRatio = x;
            config.yRatio = y;
        }
    }

    private float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}

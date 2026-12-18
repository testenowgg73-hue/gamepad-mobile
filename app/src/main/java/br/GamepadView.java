package br.gamepadpc;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Desenha o controle e le o multitouch. */
public class GamepadView extends View {

    public interface Listener {
        void onState(int lx, int ly, int rx, int ry, int lt, int rt, int buttons);
    }

    // Mascara de botoes do XInput (Xbox 360)
    static final int UP = 0x0001, DOWN = 0x0002, LEFT = 0x0004, RIGHT = 0x0008;
    static final int START = 0x0010, BACK = 0x0020, L3 = 0x0040, R3 = 0x0080;
    static final int LB = 0x0100, RB = 0x0200;
    static final int A = 0x1000, B = 0x2000, X = 0x4000, Y = 0x8000;
    // bits internos (gatilhos), nao vao para o PC como botao
    static final int TRIG_L = 1 << 20, TRIG_R = 1 << 21;

    private static final int COL_BG = 0xFF0F1318;
    private static final int COL_BASE = 0xFF2A323B;
    private static final int COL_EDGE = 0xFF4A5560;

    private Listener listener;
    private String status = "";
    private boolean connected = false;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    // geometria
    private float lcx, lcy, rcx, rcy, sr;
    private float dcx, dcy, dh;
    private float fcx, fcy, fOff, fR;
    private float smallR, l3x, l3y, r3x, r3y;
    private final RectF rLB = new RectF(), rRB = new RectF(), rLT = new RectF(), rRT = new RectF();
    private final RectF rBack = new RectF(), rStart = new RectF();

    // estado
    private int leftId = -1, rightId = -1;
    private float lxn, lyn, rxn, ryn; // -1..1, y para baixo (tela)
    private int buttons = 0;
    private int lastSent = Integer.MIN_VALUE;
    private int lastLx, lastLy, lastRx, lastRy, lastB;

    public GamepadView(Context context) {
        super(context);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(3f);
        stroke.setColor(COL_EDGE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(Color.WHITE);
        setKeepScreenOn(true);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setStatus(String s, boolean isConnected) {
        status = s;
        connected = isConnected;
        postInvalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        sr = 0.17f * h;
        lcx = 0.15f * w;
        lcy = 0.50f * h;
        rcx = 0.67f * w;
        rcy = 0.77f * h;

        dcx = 0.33f * w;
        dcy = 0.77f * h;
        dh = 0.15f * h;

        fcx = 0.85f * w;
        fcy = 0.52f * h;
        fOff = 0.12f * h;
        fR = 0.075f * h;

        rLT.set(0.04f * w, 0.03f * h, 0.22f * w, 0.15f * h);
        rLB.set(0.04f * w, 0.17f * h, 0.22f * w, 0.29f * h);
        rRT.set(0.78f * w, 0.03f * h, 0.96f * w, 0.15f * h);
        rRB.set(0.78f * w, 0.17f * h, 0.96f * w, 0.29f * h);

        rBack.set(0.38f * w, 0.20f * h, 0.48f * w, 0.28f * h);
        rStart.set(0.52f * w, 0.20f * h, 0.62f * w, 0.28f * h);

        smallR = 0.045f * h;
        l3x = 0.43f * w;
        l3y = 0.45f * h;
        r3x = 0.57f * w;
        r3y = 0.45f * h;
    }

    // ---------------------------------------------------------------- toque

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int id = e.getPointerId(idx);
            float x = e.getX(idx), y = e.getY(idx);
            if (leftId < 0 && dist(x, y, lcx, lcy) <= sr * 1.5f) {
                leftId = id;
            } else if (rightId < 0 && dist(x, y, rcx, rcy) <= sr * 1.5f) {
                rightId = id;
            }
        }

        boolean cancel = action == MotionEvent.ACTION_CANCEL;
        int skipId = -1;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            skipId = e.getPointerId(idx);
        }

        int b = 0;
        float lx = 0, ly = 0, rx = 0, ry = 0;
        if (!cancel) {
            for (int i = 0; i < e.getPointerCount(); i++) {
                int id = e.getPointerId(i);
                if (id == skipId) continue;
                float x = e.getX(i), y = e.getY(i);
                if (id == leftId) {
                    float[] v = stick(x, y, lcx, lcy);
                    lx = v[0];
                    ly = v[1];
                } else if (id == rightId) {
                    float[] v = stick(x, y, rcx, rcy);
                    rx = v[0];
                    ry = v[1];
                } else {
                    b |= hitButtons(x, y);
                }
            }
        }

        if (cancel || action == MotionEvent.ACTION_UP) {
            leftId = -1;
            rightId = -1;
        } else if (action == MotionEvent.ACTION_POINTER_UP) {
            if (skipId == leftId) leftId = -1;
            if (skipId == rightId) rightId = -1;
        }

        int newlyPressed = b & ~buttons & (A | B | X | Y | LB | RB | START | BACK | L3 | R3 | TRIG_L | TRIG_R);
        if (newlyPressed != 0) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }

        lxn = lx;
        lyn = ly;
        rxn = rx;
        ryn = ry;
        buttons = b;
        invalidate();
        emit();
        return true;
    }

    private void emit() {
        int lx = (int) (lxn * 32767f);
        int ly = (int) (-lyn * 32767f); // tela: y para baixo; XInput: y para cima
        int rx = (int) (rxn * 32767f);
        int ry = (int) (-ryn * 32767f);
        int lt = (buttons & TRIG_L) != 0 ? 255 : 0;
        int rt = (buttons & TRIG_R) != 0 ? 255 : 0;
        int pad = buttons & 0xFFFF;
        if (lx == lastLx && ly == lastLy && rx == lastRx && ry == lastRy && pad == lastB
                && lt == (lastSent & 0xFF) && rt == ((lastSent >> 8) & 0xFF)) {
            return;
        }
        lastLx = lx;
        lastLy = ly;
        lastRx = rx;
        lastRy = ry;
        lastB = pad;
        lastSent = lt | (rt << 8);
        if (listener != null) listener.onState(lx, ly, rx, ry, lt, rt, pad);
    }

    private static float dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Posicao do dedo em relacao ao centro do analogico, limitada a 1.0, com zona morta. */
    private float[] stick(float x, float y, float cx, float cy) {
        float dx = (x - cx) / sr, dy = (y - cy) / sr;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d > 1f) {
            dx /= d;
            dy /= d;
            d = 1f;
        }
        if (d < 0.08f) return new float[]{0f, 0f};
        return new float[]{dx, dy};
    }

    private int hitButtons(float x, float y) {
        int b = 0;
        if (rLB.contains(x, y)) b |= LB;
        if (rRB.contains(x, y)) b |= RB;
        if (rLT.contains(x, y)) b |= TRIG_L;
        if (rRT.contains(x, y)) b |= TRIG_R;
        if (rBack.contains(x, y)) b |= BACK;
        if (rStart.contains(x, y)) b |= START;
        if (dist(x, y, l3x, l3y) <= smallR * 1.3f) b |= L3;
        if (dist(x, y, r3x, r3y) <= smallR * 1.3f) b |= R3;

        float hit = fR * 1.25f;
        if (dist(x, y, fcx, fcy + fOff) <= hit) b |= A;
        if (dist(x, y, fcx + fOff, fcy) <= hit) b |= B;
        if (dist(x, y, fcx - fOff, fcy) <= hit) b |= X;
        if (dist(x, y, fcx, fcy - fOff) <= hit) b |= Y;

        float dx = x - dcx, dy = y - dcy, lim = dh * 1.2f, t = dh * 0.3f;
        if (Math.abs(dx) <= lim && Math.abs(dy) <= lim) {
            if (dy < -t) b |= UP;
            if (dy > t) b |= DOWN;
            if (dx < -t) b |= LEFT;
            if (dx > t) b |= RIGHT;
        }
        return b;
    }

    // --------------------------------------------------------------- desenho

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(COL_BG);

        text.setTextSize(getHeight() * 0.05f);
        text.setColor(connected ? 0xFF5BE37D : 0xFFB0B8C0);
        c.drawText(status, getWidth() / 2f, getHeight() * 0.09f, text);
        text.setColor(Color.WHITE);

        drawRect(c, rLT, "LT", (buttons & TRIG_L) != 0);
        drawRect(c, rLB, "LB", (buttons & LB) != 0);
        drawRect(c, rRT, "RT", (buttons & TRIG_R) != 0);
        drawRect(c, rRB, "RB", (buttons & RB) != 0);
        drawRect(c, rBack, "BACK", (buttons & BACK) != 0);
        drawRect(c, rStart, "START", (buttons & START) != 0);

        drawCircle(c, l3x, l3y, smallR, COL_BASE, "L3", (buttons & L3) != 0);
        drawCircle(c, r3x, r3y, smallR, COL_BASE, "R3", (buttons & R3) != 0);

        drawCircle(c, fcx, fcy + fOff, fR, 0xFF2E9E4B, "A", (buttons & A) != 0);
        drawCircle(c, fcx + fOff, fcy, fR, 0xFFC9382F, "B", (buttons & B) != 0);
        drawCircle(c, fcx - fOff, fcy, fR, 0xFF2F68C9, "X", (buttons & X) != 0);
        drawCircle(c, fcx, fcy - fOff, fR, 0xFFC9A01F, "Y", (buttons & Y) != 0);

        drawDpad(c);
        drawStick(c, lcx, lcy, lxn, lyn, leftId >= 0);
        drawStick(c, rcx, rcy, rxn, ryn, rightId >= 0);
    }

    private int lighten(int col) {
        int r = Color.red(col), g = Color.green(col), b = Color.blue(col);
        return Color.rgb(r + (255 - r) * 55 / 100, g + (255 - g) * 55 / 100, b + (255 - b) * 55 / 100);
    }

    private void drawRect(Canvas c, RectF r, String label, boolean pressed) {
        fill.setColor(pressed ? 0xFF5A9BFF : COL_BASE);
        float rad = r.height() * 0.25f;
        c.drawRoundRect(r, rad, rad, fill);
        c.drawRoundRect(r, rad, rad, stroke);
        text.setTextSize(r.height() * 0.42f);
        c.drawText(label, r.centerX(), r.centerY() - (text.ascent() + text.descent()) / 2f, text);
    }

    private void drawCircle(Canvas c, float x, float y, float r, int col, String label, boolean pressed) {
        fill.setColor(pressed ? lighten(col) : col);
        c.drawCircle(x, y, r, fill);
        c.drawCircle(x, y, r, stroke);
        text.setTextSize(r * 0.85f);
        c.drawText(label, x, y - (text.ascent() + text.descent()) / 2f, text);
    }

    private void drawDpad(Canvas c) {
        float aw = dh * 0.66f;
        RectF up = new RectF(dcx - aw / 2, dcy - dh, dcx + aw / 2, dcy);
        RectF dn = new RectF(dcx - aw / 2, dcy, dcx + aw / 2, dcy + dh);
        RectF lf = new RectF(dcx - dh, dcy - aw / 2, dcx, dcy + aw / 2);
        RectF rt = new RectF(dcx, dcy - aw / 2, dcx + dh, dcy + aw / 2);
        dpadArm(c, up, (buttons & UP) != 0);
        dpadArm(c, dn, (buttons & DOWN) != 0);
        dpadArm(c, lf, (buttons & LEFT) != 0);
        dpadArm(c, rt, (buttons & RIGHT) != 0);
    }

    private void dpadArm(Canvas c, RectF r, boolean pressed) {
        fill.setColor(pressed ? 0xFF5A9BFF : COL_BASE);
        c.drawRoundRect(r, 12f, 12f, fill);
        c.drawRoundRect(r, 12f, 12f, stroke);
    }

    private void drawStick(Canvas c, float cx, float cy, float nx, float ny, boolean active) {
        fill.setColor(0xFF1B2128);
        c.drawCircle(cx, cy, sr, fill);
        c.drawCircle(cx, cy, sr, stroke);
        fill.setColor(active ? 0xFF5A9BFF : 0xFF3B4652);
        float kr = sr * 0.5f;
        c.drawCircle(cx + nx * sr, cy + ny * sr, kr, fill);
        c.drawCircle(cx + nx * sr, cy + ny * sr, kr, stroke);
    }
}

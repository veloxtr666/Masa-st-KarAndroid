package com.example.kar;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.provider.Settings;
import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.os.IBinder;
import android.view.*;
import android.widget.*;
import java.util.*;

public class KarServisi extends Service {
    private WindowManager wm;
    private KarView kar;
    private LinearLayout dugmeler;
    private WindowManager.LayoutParams karAyar;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("kar", "Kar", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "kar")
                .setSmallIcon(android.R.drawable.star_on).setContentTitle("Kar yağıyor").build());

        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        kar = new KarView(this);
        karAyar = ayar(-1, -1, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        karAyar.alpha = 0.8f;   // Android 12+: alttaki uygulamaya dokunulabilsin
        wm.addView(kar, karAyar);

        dugmeler = new LinearLayout(this);
        dugme("Oyna", b -> {   // açıkken parmakla süpürülür, kapalıyken telefon normal kullanılır
            karAyar.flags ^= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            wm.updateViewLayout(kar, karAyar);
            boolean acik = (karAyar.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0;
            ((Button) b).setText(acik ? "Bitti" : "Oyna");
        });
        dugme("Adam", b -> kar.adamYap());
        dugme("Savaş", b -> kar.savas = !kar.savas);
        dugme("İkon", b -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        dugme("Kapat", b -> stopSelf());
        WindowManager.LayoutParams d = ayar(-2, -2, 0);
        d.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        d.y = 80;
        wm.addView(dugmeler, d);
    }

    private void dugme(String yazi, View.OnClickListener is) {
        Button b = new Button(this);
        b.setText(yazi);
        b.setOnClickListener(is);
        dugmeler.addView(b, new LinearLayout.LayoutParams(190, -2));
    }

    private WindowManager.LayoutParams ayar(int w, int h, int ek) {
        return new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | ek, PixelFormat.TRANSLUCENT);
    }

    @Override
    public void onDestroy() {
        wm.removeView(kar);
        wm.removeView(dugmeler);
        super.onDestroy();
    }

    // Yalnızca tıklanabilir öğelerin yerini okur; metin okumaz, bir şey kaydetmez
    public static class Gozu extends AccessibilityService {
        static volatile List<Rect> kutular = new ArrayList<>();
        private long son;
        @Override public void onAccessibilityEvent(AccessibilityEvent e) {
            if (System.currentTimeMillis() - son < 300) return;
            son = System.currentTimeMillis();
            AccessibilityNodeInfo kok = getRootInActiveWindow();
            if (kok == null || getPackageName().contentEquals(kok.getPackageName())) return;
            List<Rect> yeni = new ArrayList<>();
            tara(kok, yeni, 0);
            kutular = yeni;
        }
        private void tara(AccessibilityNodeInfo n, List<Rect> l, int derinlik) {
            if (n == null || derinlik > 25 || l.size() >= 40 || !n.isVisibleToUser()) return;
            Rect b = new Rect();
            n.getBoundsInScreen(b);
            if (n.isClickable() && b.width() > 80 && b.width() < 450 && b.height() > 80 && b.height() < 450) l.add(b);
            for (int i = 0; i < n.getChildCount(); i++) tara(n.getChild(i), l, derinlik + 1);
        }
        @Override public void onInterrupt() {}
        @Override public boolean onUnbind(Intent i) { kutular = new ArrayList<>(); return false; }
    }

    static class Adam {
        float x;
        final List<Float> toplar = new ArrayList<>();
        int sapka, atki, sekil, can = 3;
    }

    static class KarView extends View {
        final Random r = new Random();
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[] yer = new float[101];
        final float[][] tane = new float[150][3];
        final List<Adam> adamlar = new ArrayList<>();
        final Map<String, Float> ikonKar = new HashMap<>();
        final int[] yerim = new int[2];
        final int[] RENK = {0xFFE5383B, 0xFF1D6FD8, 0xFF2A9D5C, 0xFFF2B705, 0xFF7B4FC9, 0xFF222831};
        boolean savas;
        int kare;
        float top, px, py, ilkX, ilkY;
        Adam secili;

        KarView(Context c) {
            super(c);
            Arrays.fill(yer, 40);
            for (float[] t : tane) { t[0] = r.nextFloat(); t[1] = r.nextFloat(); t[2] = 3 + r.nextFloat() * 6; }
        }

        void ekle(Adam a) {
            if (adamlar.size() >= 6) adamlar.remove(0);
            adamlar.add(a);
        }

        void adamYap() {
            Adam a = new Adam();
            a.x = getWidth() * (0.1f + r.nextFloat() * 0.8f);
            Collections.addAll(a.toplar, 66f, 48f, 36f);
            a.sapka = r.nextInt(4);
            a.atki = r.nextInt(RENK.length);
            ekle(a);
        }

        float boy(Adam a) {
            float t = 0;
            for (float q : a.toplar) t += q * 1.6f;
            return t;
        }

        Adam bul(float x, float y) {
            for (Adam a : adamlar)
                if (Math.abs(x - a.x) < 90 && y > getHeight() - 50 - boy(a) - 70) return a;
            return null;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX(), y = e.getY();
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                px = ilkX = x; py = ilkY = y; top = 0;
                secili = bul(x, y);
                if (secili != null && secili.toplar.size() < 3) secili = null;
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_UP) {
                if (secili != null && Math.hypot(x - ilkX, y - ilkY) < 30) {
                    float d = (getHeight() - y) / boy(secili);
                    if (d > 0.7f) secili.sapka = (secili.sapka + 1) % 4;          // kafa: şapka
                    else if (d > 0.4f) secili.atki = (secili.atki + 1) % RENK.length; // orta: atkı
                    else secili.sekil = (secili.sekil + 1) % 3;                   // alt: şekil
                } else if (top > 25) {   // toplanan karı bırak
                    Adam a = bul(x, y);
                    if (a != null && a.toplar.size() < 3) a.toplar.add(a.toplar.get(a.toplar.size() - 1) * 0.73f);
                    else if (a == null) {
                        a = new Adam(); a.x = x;
                        a.toplar.add(Math.max(55, Math.min(80, top)));
                        ekle(a);
                    }
                }
                top = 0;
                return true;
            }
            if (secili == null) {
                for (int k = 0; k <= 10; k++) supur(px + (x - px) * k / 10, py + (y - py) * k / 10);
            }
            px = x; py = y;
            return true;
        }

        void supur(float x, float y) {
            for (int i = 0; i <= 100; i++) {
                if (Math.abs(i * getWidth() / 100f - x) < 60 && y > getHeight() - yer[i] - 60) {
                    float yeni = Math.max(0, Math.min(yer[i], getHeight() - y - 20));
                    top = Math.min(90, top + (yer[i] - yeni) * 0.12f);
                    yer[i] = yeni;
                }
            }
            for (Rect b : Gozu.kutular) {
                String ad = b.left + "," + b.top;
                Float k = ikonKar.get(ad);
                if (k != null && k > 0 && b.contains((int) x + yerim[0], (int) y + yerim[1])) {
                    top = Math.min(90, top + k * 0.3f);
                    ikonKar.put(ad, 0f);
                }
            }
        }

        void daire(Canvas c, float x, float y, float cap, int renk) {
            p.setColor(renk);
            c.drawCircle(x, y, cap, p);
        }

        void ciz(Canvas c, Adam a, float taban) {
            float x = a.x, y = taban, en = a.sekil == 1 ? 1.25f : 1f;
            float kafaY = y, kafaR = 0, boyunY = y;
            for (int i = 0; i < a.toplar.size(); i++) {
                float q = a.toplar.get(i), m = y - q * 0.85f;
                p.setColor(Color.WHITE);
                if (a.sekil == 2) c.drawRoundRect(x - q, m - q, x + q, m + q, q * 0.35f, q * 0.35f, p);
                else c.drawOval(x - q * en, m - q, x + q * en, m + q, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); p.setColor(0xFFBFD4EC);
                if (a.sekil == 2) c.drawRoundRect(x - q, m - q, x + q, m + q, q * 0.35f, q * 0.35f, p);
                else c.drawOval(x - q * en, m - q, x + q * en, m + q, p);
                p.setStyle(Paint.Style.FILL);
                kafaY = m; kafaR = q; y -= q * 1.6f;
                if (i == 1) boyunY = m - q * 0.8f;
            }
            if (a.toplar.size() < 3) return;
            daire(c, x - 13, kafaY - 9, 5, Color.BLACK); daire(c, x + 13, kafaY - 9, 5, Color.BLACK);
            daire(c, x, kafaY + 6, 8, 0xFFFF8C1A);
            p.setColor(RENK[a.atki]);
            c.drawRoundRect(x - 38, boyunY - 9, x + 38, boyunY + 9, 9, 9, p);
            c.drawRect(x + 14, boyunY, x + 30, boyunY + 50, p);
            float t = kafaY - kafaR * 0.75f;
            int renk = RENK[(a.atki + 1) % RENK.length];
            if (a.sapka == 0) {   // silindir
                p.setColor(0xFF222831);
                c.drawRect(x - 24, t - 45, x + 24, t, p); c.drawRect(x - 38, t - 6, x + 38, t + 4, p);
            } else if (a.sapka == 1) {   // bere
                p.setColor(renk);
                c.drawArc(x - 32, t - 28, x + 32, t + 30, 180, 180, true, p);
                daire(c, x, t - 30, 10, Color.LTGRAY);
            } else if (a.sapka == 2) {   // Noel şapkası
                Path s = new Path();
                s.moveTo(x - 32, t + 4); s.lineTo(x + 32, t + 4); s.lineTo(x + 38, t - 52); s.close();
                p.setColor(0xFFD62828); c.drawPath(s, p);
                daire(c, x + 38, t - 52, 9, Color.LTGRAY);
            }
            for (int k = 0; k < a.can; k++) daire(c, x - 24 + k * 24, t - 72, 7, 0xFFE5383B);
        }

        @Override
        protected void onDraw(Canvas c) {
            int W = getWidth(), H = getHeight();
            kare++;
            for (int k = 0; k < 3; k++) {
                int i = r.nextInt(101);
                yer[i] = Math.min(220, yer[i] + 2);
            }
            Path yol = new Path();
            yol.moveTo(0, H);
            for (int i = 0; i <= 100; i++) yol.lineTo(i * W / 100f, H - yer[i]);
            yol.lineTo(W, H);
            p.setColor(Color.WHITE);
            c.drawPath(yol, p);

            getLocationOnScreen(yerim);
            if (ikonKar.size() > 500) ikonKar.clear();
            for (Rect b : Gozu.kutular) {   // ikonların üstünde birikme
                String ad = b.left + "," + b.top;
                Float eski = ikonKar.get(ad);
                float k = Math.min(30, (eski == null ? 4 : eski) + 0.08f);
                ikonKar.put(ad, k);
                if (k < 2) continue;
                float sol = b.left - yerim[0], ust = b.top - yerim[1] + b.height() * 0.08f;
                p.setColor(Color.WHITE);
                c.drawOval(sol + b.width() * 0.1f, ust - k, sol + b.width() * 0.9f, ust + k * 0.6f, p);
            }
            for (Adam a : adamlar) ciz(c, a, H - 50);
            if (savas) {   // tamamlanmış kardan adamlar sırayla atar
                List<Adam> hazir = new ArrayList<>();
                for (Adam a : adamlar) if (a.toplar.size() == 3) hazir.add(a);
                if (hazir.size() > 1) {
                    int n = hazir.size(), tur = kare / 40;
                    Adam atan = hazir.get(tur % n), hedef = hazir.get((tur + 1) % n);
                    float f = (kare % 40) / 40f;
                    daire(c, atan.x + (hedef.x - atan.x) * f, H - 240 - (float) Math.sin(f * Math.PI) * 300, 22, 0xFFDCEBFA);
                    if (kare % 40 == 39 && --hedef.can <= 0) adamlar.remove(hedef);
                }
            }
            if (top > 3) daire(c, px, py - 60, top, 0xFFF4F9FF);
            for (float[] t : tane) {
                t[1] += t[2] / 2000;
                if (t[1] > 1) t[1] = 0;
                daire(c, t[0] * W + (float) Math.sin((kare + t[2] * 50) / 30) * 15, t[1] * H, t[2], Color.WHITE);
            }
            postInvalidateDelayed(33);
        }
    }
}

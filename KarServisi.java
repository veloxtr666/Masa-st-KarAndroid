package com.example.kar;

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
        dugme("Küre", b -> {   // açıkken parmakla süpürülür, kapalıyken telefon normal kullanılır
            karAyar.flags ^= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            wm.updateViewLayout(kar, karAyar);
            boolean acik = (karAyar.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0;
            ((Button) b).setText(acik ? "Bitti" : "Küre");
        });
        dugme("Adam", b -> kar.adamYap());
        dugme("Savaş", b -> kar.savas = !kar.savas);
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
        dugmeler.addView(b, new LinearLayout.LayoutParams(200, -2));
    }

    private WindowManager.LayoutParams ayar(int w, int h, int ek) {
        return new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | ek, PixelFormat.TRANSLUCENT);
    }

    @Override
    public void onDestroy() {
        wm.removeView(kar);
        wm.removeView(dugmeler);
        super.onDestroy();
    }

    static class KarView extends View {
        final Random r = new Random();
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[] yer = new float[101];
        final float[][] tane = new float[150][3];
        final List<float[]> adamlar = new ArrayList<>();   // {x oranı, can}
        boolean savas;
        int kare;

        KarView(Context c) {
            super(c);
            Arrays.fill(yer, 30);
            for (float[] t : tane) { t[0] = r.nextFloat(); t[1] = r.nextFloat(); t[2] = 3 + r.nextFloat() * 6; }
        }

        void adamYap() {
            if (adamlar.size() >= 5) adamlar.remove(0);
            adamlar.add(new float[]{0.1f + r.nextFloat() * 0.8f, 3});
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            for (int i = 0; i <= 100; i++) {
                float x = i * getWidth() / 100f;
                if (Math.abs(x - e.getX()) < 80 && e.getY() > getHeight() - yer[i] - 100)
                    yer[i] = Math.max(0, Math.min(yer[i], getHeight() - e.getY() - 30));
            }
            return true;
        }

        void daire(Canvas c, float x, float y, float cap, int renk) {
            p.setColor(renk);
            c.drawCircle(x, y, cap, p);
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

            for (float[] a : adamlar) {
                float x = a[0] * W, y = H - 100;
                daire(c, x, y, 66, 0xFFCFE0F2); daire(c, x, y - 5, 60, Color.WHITE);
                daire(c, x, y - 90, 48, 0xFFCFE0F2); daire(c, x, y - 95, 43, Color.WHITE);
                daire(c, x, y - 165, 36, Color.WHITE);
                daire(c, x - 13, y - 175, 5, Color.BLACK); daire(c, x + 13, y - 175, 5, Color.BLACK);
                daire(c, x, y - 160, 8, 0xFFFF8C1A);
                p.setColor(0xFFE5383B);
                c.drawRect(x - 36, y - 138, x + 36, y - 122, p);
                for (int k = 0; k < a[1]; k++) daire(c, x - 24 + k * 24, y - 225, 8, 0xFFE5383B);
            }
            if (savas && adamlar.size() > 1) {   // sırayla birbirlerine atarlar
                int n = adamlar.size(), tur = kare / 40;
                float[] atan = adamlar.get(tur % n), hedef = adamlar.get((tur + 1) % n);
                float f = (kare % 40) / 40f;
                float x = (atan[0] + (hedef[0] - atan[0]) * f) * W;
                daire(c, x, H - 240 - (float) Math.sin(f * Math.PI) * 300, 22, 0xFFDCEBFA);
                if (kare % 40 == 39 && --hedef[1] <= 0) adamlar.remove(hedef);
            }
            for (float[] t : tane) {
                t[1] += t[2] / 2000;
                if (t[1] > 1) t[1] = 0;
                daire(c, t[0] * W + (float) Math.sin((kare + t[2] * 50) / 30) * 15, t[1] * H, t[2], Color.WHITE);
            }
            postInvalidateDelayed(33);
        }
    }
}

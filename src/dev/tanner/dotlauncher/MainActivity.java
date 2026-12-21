package dev.tanner.dotlauncher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {

    // Personalization lives in config.properties / config.local.properties (see README).
    static final String NAME = Config.NAME;
    static final String[] FAVORITES = Config.FAVORITES;
    static final int RED = Config.ACCENT;
    static final int BG = 0xFF04060B;

    DotView view;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new DotView(this);
        setContentView(view);
    }
    @Override protected void onResume() { super.onResume(); view.start(); }
    @Override protected void onPause() { super.onPause(); view.stop(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); view.reset(); }
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        return view.key(k) || super.onKeyDown(k, e);
    }

    static class Item {
        String label; Intent intent; ResolveInfo ri; boolean[] logo; boolean sys; long installed;
        Item(String l, Intent i, ResolveInfo r) { label = l; intent = i; ri = r; }
    }

    static class DotView extends View {
        final Context ctx;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint bgPaint = new Paint();
        final Handler h = new Handler();
        List<Item> favs = new ArrayList<>(), all = new ArrayList<>(), cur = favs;
        boolean allMode = false;
        int sel = 0;
        String timeStr = "", dateStr = "";
        String tempStr = null; int wx = -1;
        Double lat, lon;
        long lastWx = 0;

        static final HashMap<Character, String[]> GL = new HashMap<>();
        static final String[] FONT = {
            "A","01110/10001/10001/11111/10001/10001/10001",
            "B","11110/10001/10001/11110/10001/10001/11110",
            "C","01110/10001/10000/10000/10000/10001/01110",
            "D","11110/10001/10001/10001/10001/10001/11110",
            "E","11111/10000/10000/11110/10000/10000/11111",
            "F","11111/10000/10000/11110/10000/10000/10000",
            "G","01110/10001/10000/10111/10001/10001/01111",
            "H","10001/10001/10001/11111/10001/10001/10001",
            "I","01110/00100/00100/00100/00100/00100/01110",
            "J","00111/00010/00010/00010/00010/10010/01100",
            "K","10001/10010/10100/11000/10100/10010/10001",
            "L","10000/10000/10000/10000/10000/10000/11111",
            "M","10001/11011/10101/10101/10001/10001/10001",
            "N","10001/11001/10101/10011/10001/10001/10001",
            "O","01110/10001/10001/10001/10001/10001/01110",
            "P","11110/10001/10001/11110/10000/10000/10000",
            "Q","01110/10001/10001/10001/10101/10010/01101",
            "R","11110/10001/10001/11110/10100/10010/10001",
            "S","01111/10000/10000/01110/00001/00001/11110",
            "T","11111/00100/00100/00100/00100/00100/00100",
            "U","10001/10001/10001/10001/10001/10001/01110",
            "V","10001/10001/10001/10001/10001/01010/00100",
            "W","10001/10001/10001/10101/10101/11011/10001",
            "X","10001/10001/01010/00100/01010/10001/10001",
            "Y","10001/10001/01010/00100/00100/00100/00100",
            "Z","11111/00001/00010/00100/01000/10000/11111",
            "0","01110/10001/10011/10101/11001/10001/01110",
            "1","00100/01100/00100/00100/00100/00100/01110",
            "2","01110/10001/00001/00010/00100/01000/11111",
            "3","11110/00001/00001/01110/00001/00001/11110",
            "4","00010/00110/01010/10010/11111/00010/00010",
            "5","11111/10000/11110/00001/00001/10001/01110",
            "6","00110/01000/10000/11110/10001/10001/01110",
            "7","11111/00001/00010/00100/01000/01000/01000",
            "8","01110/10001/10001/01110/10001/10001/01110",
            "9","01110/10001/10001/01111/00001/00010/01100",
            ":","0/1/1/0/1/1/0",
            ".","0/0/0/0/0/1/1",
            "°","0110/1001/1001/0110/0000/0000/0000",
            "-","00000/00000/00000/11111/00000/00000/00000",
            "+","00000/00100/00100/11111/00100/00100/00000",
            " ","000/000/000/000/000/000/000",
            "?","01110/10001/00010/00100/00100/00000/00100"
        };
        static {
            for (int i = 0; i < FONT.length; i += 2) GL.put(FONT[i].charAt(0), FONT[i + 1].split("/"));
        }
        static final String[] CLOUD = {"000111000","001111100","011111110","111111111","111111111","011111110"};
        static final String[] SUN = {"0001000","1001001","0011100","0111110","0011100","1001001","0001000"};
        static final String[] RAIN = {"000111000","001111100","011111110","111111111","000000000","010010010","100100100"};
        static final String[] SNOW = {"000111000","001111100","011111110","111111111","000000000","010101010","000000000"};

        DotView(Context c) {
            super(c);
            ctx = c;
            setFocusable(true);
            setKeepScreenOn(false);
            tick();
        }

        @Override protected void onSizeChanged(int w, int hh, int ow, int oh) {
            bgPaint.setShader(new RadialGradient(w * 0.08f, hh * 0.42f, hh * 0.75f,
                0x30EB3B2D, 0x00000000, Shader.TileMode.CLAMP));
        }

        final Runnable ticker = new Runnable() { public void run() { tick(); h.postDelayed(this, 15000); } };
        final BroadcastReceiver pkgs = new BroadcastReceiver() {
            public void onReceive(Context c, Intent i) { load(); invalidate(); } };
        boolean registered = false;
        void start() {
            if (!registered) {
                IntentFilter f = new IntentFilter();
                f.addAction(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED);
                f.addAction(Intent.ACTION_PACKAGE_REPLACED); f.addDataScheme("package");
                ctx.registerReceiver(pkgs, f); registered = true;
            }
            load();
            h.removeCallbacks(ticker);
            h.post(ticker);
        }
        void stop() {
            h.removeCallbacks(ticker);
            if (registered) { try { ctx.unregisterReceiver(pkgs); } catch (Exception e) {} registered = false; }
        }
        void reset() { allMode = false; cur = favs; sel = 0; invalidate(); }

        void tick() {
            Date d = new Date();
            timeStr = new SimpleDateFormat("h:mm a", Locale.US).format(d).toUpperCase(Locale.US);
            dateStr = new SimpleDateFormat("EEE MMM d", Locale.US).format(d).toUpperCase(Locale.US);
            if (System.currentTimeMillis() - lastWx > 20 * 60 * 1000L) { lastWx = System.currentTimeMillis(); fetchWeather(); }
            invalidate();
        }

        void fetchWeather() {
            new Thread(new Runnable() { public void run() {
                try {
                    if (!Config.WEATHER) return;
                    if (lat == null && !Double.isNaN(Config.LAT) && !Double.isNaN(Config.LON)) {
                        lat = Config.LAT; lon = Config.LON;
                    }
                    if (lat == null) {
                        JSONObject o = new JSONObject(http("https://ipwho.is/"));
                        lat = o.getDouble("latitude"); lon = o.getDouble("longitude");
                    }
                    String u = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                        + "&current=temperature_2m,weather_code&temperature_unit=" + Config.UNITS;
                    JSONObject c = new JSONObject(http(u)).getJSONObject("current");
                    tempStr = Math.round(c.getDouble("temperature_2m")) + "°";
                    wx = c.getInt("weather_code");
                    postInvalidate();
                } catch (Exception e) { lastWx = 0; }
            }}).start();
        }

        static String http(String u) throws Exception {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l);
            r.close();
            return sb.toString();
        }

        void load() {
            PackageManager pm = ctx.getPackageManager();
            LinkedHashMap<String, Item> map = new LinkedHashMap<>();
            String[] cats = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
            for (String cat : cats) {
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
                for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
                    String pkg = r.activityInfo.packageName;
                    if (pkg.equals(ctx.getPackageName()) || map.containsKey(pkg)) continue;
                    Intent i = new Intent(Intent.ACTION_MAIN).addCategory(cat)
                        .setClassName(pkg, r.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    Item it = new Item(r.loadLabel(pm).toString(), i, r);
                    int fl = r.activityInfo.applicationInfo.flags;
                    it.sys = (fl & ApplicationInfo.FLAG_SYSTEM) != 0;
                    try { it.installed = pm.getPackageInfo(pkg, 0).firstInstallTime; } catch (Exception e) {}
                    map.put(pkg, it);
                }
            }
            all = new ArrayList<>(map.values());
            Collections.sort(all, new Comparator<Item>() {
                public int compare(Item a, Item b) { return a.label.compareToIgnoreCase(b.label); } });
            favs = new ArrayList<>();
            for (String k : FAVORITES) {
                Item f = find(k);
                if (f != null && !favs.contains(f)) favs.add(f);
            }
            if (Config.AUTO_ADD) {
                List<Item> extra = new ArrayList<>();
                for (Item i : all) if (!i.sys && !favs.contains(i) && !excluded(i.label)) extra.add(i);
                Collections.sort(extra, new Comparator<Item>() {
                    public int compare(Item a, Item b) { return Long.compare(b.installed, a.installed); } });
                favs.addAll(extra);
                StringBuilder sb = new StringBuilder();
                for (Item i : extra) sb.append(i.label).append(" | ");
                android.util.Log.i("DotHome", "auto-added: " + sb);
            }
            cur = allMode ? all : favs;
            if (sel >= cur.size()) sel = 0;
        }

        static boolean excluded(String label) {
            String l = label.toLowerCase(Locale.US);
            for (String x : Config.AUTO_EXCLUDE) if (!x.isEmpty() && l.contains(x.toLowerCase(Locale.US))) return true;
            return false;
        }

        Item find(String k) {
            k = k.toLowerCase(Locale.US);
            for (Item i : all) if (i.label.equalsIgnoreCase(k)) return i;
            for (Item i : all) if (i.label.toLowerCase(Locale.US).startsWith(k)) return i;
            for (Item i : all) if (i.label.toLowerCase(Locale.US).contains(k)) return i;
            return null;
        }

        boolean key(int k) {
            int n = cur.size();
            switch (k) {
                case KeyEvent.KEYCODE_DPAD_DOWN: if (n > 0) sel = (sel + 1) % n; invalidate(); return true;
                case KeyEvent.KEYCODE_DPAD_UP: if (n > 0) sel = (sel + n - 1) % n; invalidate(); return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_MENU:
                    if (!allMode) { allMode = true; cur = all; sel = 0; invalidate(); }
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_BACK:
                    if (allMode) { allMode = false; cur = favs; sel = 0; invalidate(); }
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (n > 0) { try { ctx.startActivity(cur.get(sel).intent); } catch (Exception e) {} }
                    return true;
            }
            return false;
        }

        static String[] glyph(char c) {
            String[] g = GL.get(Character.toUpperCase(c));
            return g != null ? g : GL.get('?');
        }
        static float textW(String s, float p) {
            float w = 0;
            for (int i = 0; i < s.length(); i++) w += (glyph(s.charAt(i))[0].length() + 1) * p;
            return w - p;
        }
        void text(Canvas cv, String s, float x, float y, float p, int color, int off, boolean glow) {
            float cx0 = x;
            for (int i = 0; i < s.length(); i++) {
                String[] g = glyph(s.charAt(i));
                int w = g[0].length();
                for (int r = 0; r < 7; r++) for (int c = 0; c < w; c++) {
                    float cx = cx0 + (c + 0.5f) * p, cy = y + (r + 0.5f) * p;
                    if (g[r].charAt(c) == '1') {
                        if (glow) { paint.setColor((color & 0x00FFFFFF) | 0x30000000); cv.drawCircle(cx, cy, p * 0.9f, paint); }
                        paint.setColor(color); cv.drawCircle(cx, cy, p * 0.38f, paint);
                    } else if (off > 0) {
                        paint.setColor((off << 24) | 0x00FFFFFF); cv.drawCircle(cx, cy, p * 0.18f, paint);
                    }
                }
                cx0 += (w + 1) * p;
            }
        }
        void bitmap(Canvas cv, String[] b, float x, float y, float p, int color) {
            paint.setColor(color);
            for (int r = 0; r < b.length; r++) for (int c = 0; c < b[r].length(); c++)
                if (b[r].charAt(c) == '1') cv.drawCircle(x + (c + 0.5f) * p, y + (r + 0.5f) * p, p * 0.38f, paint);
        }


        static final int G = 12;
        static final String[][] LOGOS = {
            {"moonlight", "000111100000/001110000000/011100000000/011100000000/111000000000/111000000000/111000000000/111000000000/011100000011/011110001110/001111111100/000011110000"},
            {"netflix", "110011001100/100110011001/001100110011/111111111111/100000000001/111111111111/100000000001/101110000001/101111100001/100000000001/111111111111/111111111111"},
            {"youtube", "000000000000/011111111110/111111111111/111101111111/111100111111/111100011111/111100011111/111100111111/111101111111/111111111111/011111111110/000000000000"},
            {"crunchyroll", "000000000000/111111111111/100000000001/100001100001/100111111001/100111111001/100111111001/100111111001/100001100001/100000000001/111111111111/000000000000"},
            {"plex", "111100000000/011110000000/001111000000/000111100000/000011110000/000001111000/000001111000/000011110000/000111100000/001111000000/011110000000/111100000000"},
            {"disney", "011100001110/111110011111/111110011111/011100001110/001111111100/011111111110/111111111111/111111111111/111111111111/011111111110/001111111100/000011110000"},
            {"prime", "111111111111/100000000001/100100000001/100110000001/100111000001/100111100001/100111100001/100111000001/100110000001/100100000001/100000000001/111111111111"},
            {"apple tv", "000000011000/000000110000/001111111100/011111111110/111111111111/111111111111/111111111111/111111111111/011111111110/011111111110/001110011100/000100001000"},
            {"settings", "000001100000/011001100110/011111111110/001111111100/111110011111/111100001111/111100001111/111110011111/001111111100/011111111110/011001100110/000001100000"},
            {"retroarch", "000000000000/000000000000/011111111110/111101111011/110001111101/111101111011/111111111111/111111111111/011100001110/001100001100/000000000000/000000000000"},
            {"dolphin", "000000000000/000000000000/011111111110/111101111011/110001111101/111101111011/111111111111/111111111111/011100001110/001100001100/000000000000/000000000000"},
            {"ppsspp", "000000000000/000000000000/011111111110/111101111011/110001111101/111101111011/111111111111/111111111111/011100001110/001100001100/000000000000/000000000000"},
            {"drastic", "000000000000/000000000000/011111111110/111101111011/110001111101/111101111011/111111111111/111111111111/011100001110/001100001100/000000000000/000000000000"},
            {"m64plus", "000000000000/000000000000/011111111110/111101111011/110001111101/111101111011/111111111111/111111111111/011100001110/001100001100/000000000000/000000000000"},
            {"red bull", "000000111100/000001111000/000011110000/000111100000/001111111110/000001111100/000011111000/000111110000/000111100000/001111000000/001110000000/001100000000"},
            {"vpn", "111111111111/111111111111/111111111111/111110011111/111100001111/111100001111/111110011111/111111111111/011111111110/001111111100/000111111000/000011110000"}
        };
        boolean[] custom(String label) {
            String l = label.toLowerCase(Locale.US);
            for (String[] e : LOGOS) if (l.contains(e[0])) {
                String[] rows = e[1].split("/");
                boolean[] g = new boolean[G * G];
                for (int r = 0; r < G; r++) for (int c = 0; c < G; c++) g[r * G + c] = rows[r].charAt(c) == '1';
                return g;
            }
            return null;
        }
        void ensureLogo(Item it) {
            if (it.logo != null) return;
            it.logo = custom(it.label);
            if (it.logo != null) return;
            it.logo = new boolean[G * G];
            try {
                Drawable d = it.ri.loadIcon(ctx.getPackageManager());
                int K = 6, S = G * K;
                Bitmap b = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(b);
                c.drawColor(0xFF000000);
                d.setBounds(0, 0, S, S);
                d.draw(c);
                int[] px = new int[S * S];
                b.getPixels(px, 0, S, 0, 0, S, S);
                b.recycle();
                int[][] a = new int[G * G][3];
                for (int y = 0; y < S; y++) for (int x = 0; x < S; x++) {
                    int p = px[y * S + x], ci = (y / K) * G + (x / K);
                    a[ci][0] += (p >> 16) & 255; a[ci][1] += (p >> 8) & 255; a[ci][2] += p & 255;
                }
                for (int[] v : a) { v[0] /= K * K; v[1] /= K * K; v[2] /= K * K; }
                int[] corners = {0, G - 1, G * (G - 1), G * G - 1};
                int[] bg = new int[3];
                for (int ci : corners) for (int k = 0; k < 3; k++) bg[k] += a[ci][k] / 4;
                for (int i = 0; i < G * G; i++) {
                    int dist = Math.abs(a[i][0] - bg[0]) + Math.abs(a[i][1] - bg[1]) + Math.abs(a[i][2] - bg[2]);
                    it.logo[i] = dist > 110;
                }
            } catch (Exception e) {}
        }
        void row(Canvas cv, Item it, float x, float y, float p, int color, boolean glow) {
            ensureLogo(it);
            float lp = p * 0.85f, ly = y + 3.5f * p - G * lp / 2;
            for (int r = 0; r < G; r++) for (int c = 0; c < G; c++) if (it.logo[r * G + c]) {
                float cx = x + (c + 0.5f) * lp, cy = ly + (r + 0.5f) * lp;
                if (glow) { paint.setColor((color & 0x00FFFFFF) | 0x30000000); cv.drawCircle(cx, cy, lp * 0.9f, paint); }
                paint.setColor(color); cv.drawCircle(cx, cy, lp * 0.36f, paint);
            }
            text(cv, clean(it.label), x + G * lp + 3 * p, y, p, color, 0, glow);
        }

        static String clean(String s) {
            s = s.toUpperCase(Locale.US).replaceAll("[^A-Z0-9 +.:\\-]", "").trim();
            return s.length() > 20 ? s.substring(0, 20) : s;
        }

        @Override protected void onDraw(Canvas cv) {
            float W = getWidth(), H = getHeight(), u = W / 1920f;
            cv.drawColor(BG);
            cv.drawRect(0, 0, W, H, bgPaint);

            // top-right block
            float xr = W - 110 * u, pg = 11 * u;
            String hello = "HELLO " + NAME;
            text(cv, hello, xr - textW(hello, pg), 130 * u, pg, 0xFFFFFFFF, 34, false);
            text(cv, timeStr, xr - textW(timeStr, pg), 237 * u, pg, 0xFFFFFFFF, 34, false);
            float pd = 5.5f * u;
            text(cv, dateStr, xr - textW(dateStr, pd), 342 * u, pd, 0xDDFFFFFF, 0, false);
            if (tempStr != null) {
                float pw = 6 * u;
                float tw = textW(tempStr, pw);
                text(cv, tempStr, xr - tw, 400 * u, pw, 0xDDFFFFFF, 0, false);
                String[] ic = (wx <= 1) ? SUN : (wx <= 3 || wx == 45 || wx == 48) ? CLOUD
                    : ((wx >= 71 && wx <= 77) || wx == 85 || wx == 86) ? SNOW : RAIN;
                bitmap(cv, ic, xr - tw - pw * 2 - ic[0].length() * pw, 400 * u, pw, 0xDDFFFFFF);
            }
            // "more apps" hint dots (bottom right)
            float ph = 5 * u, hx = W - 160 * u, hy = H * 0.62f;
            String[] hint = {"00100","01010","10001","01010","00100"};
            bitmap(cv, hint, hx, hy, ph, allMode ? RED : 0x66FFFFFF);

            // app wheel
            int n = cur.size();
            if (n == 0) return;
            float lx = 150 * u, psel = 10 * u, selY = 420 * u;
            int[] aBelow = {0xCCFFFFFF, 0x99FFFFFF, 0x70FFFFFF, 0x4CFFFFFF};
            int[] aAbove = {0x99FFFFFF, 0x55FFFFFF};
            Item s = cur.get(sel);
            row(cv, s, lx, selY, psel, RED, true);
            paint.setColor(0x40EB3B2D); cv.drawCircle(lx - 34 * u, selY + 3.5f * psel, 13 * u, paint);
            paint.setColor(RED); cv.drawCircle(lx - 34 * u, selY + 3.5f * psel, 6 * u, paint);
            float y = selY + 7 * psel + 5 * psel;
            for (int k = 1; k <= 4 && k < n; k++) {
                float p = psel * Math.max(0.6f, 1 - 0.12f * k);
                row(cv, cur.get((sel + k) % n), lx + k * 12 * u, y, p, aBelow[k - 1], false);
                y += 12 * p;
            }
            y = selY;
            for (int k = 1; k <= 2 && k < n; k++) {
                float p = psel * Math.max(0.6f, 1 - 0.12f * k);
                y -= 12 * p;
                row(cv, cur.get((sel + n - k) % n), lx + k * 12 * u, y, p, aAbove[k - 1], false);
            }
        }
    }
}

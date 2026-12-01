package work.denizen.hello;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.text.Html;
import android.text.InputFilter;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.util.Log;
import android.util.LruCache;
import android.util.SparseIntArray;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.List;

/**
 * Checks of the lane J4 framework additions, compiled against the real
 * android.jar so every call is the SDK's own signature. Logs one line per
 * failure and "J4 selftest: N checks passed" when all hold.
 */
final class SelfTest {
    private static final String TAG = "J4";

    private final Context context;
    private final List<String> failures = new ArrayList<>();
    private int checks;

    private SelfTest(Context context) {
        this.context = context;
    }

    static void run(Context context) {
        SelfTest t = new SelfTest(context);
        t.uri();
        t.spans();
        t.html();
        t.handlerTokens();
        t.weightsInWrapContent();
        t.radioGroup();
        t.progressLevels();
        t.collections();
        t.listView();
        t.compoundDrawables();
        t.themeOverlay();
        t.tableColumns();
        t.tableWeightedCells();
        t.layerGravity();
        t.multiplyTint();
        t.inflaterClones();
        t.calendar();
        t.velocityTracker();
        t.gestureDetector();
        t.descendantRects();
        t.focusFinder();
        t.asyncTask();
        if (t.failures.isEmpty()) {
            Log.i(TAG, "J4 selftest: " + t.checks + " checks passed");
        } else {
            for (String f : t.failures) Log.e(TAG, "J4 selftest FAILED: " + f);
        }
        // SQLite and a HandlerThread take real time: off the main thread, so the first frame does not wait.
        new Thread(() -> {
            SelfTest b = new SelfTest(context);
            b.sqlite();
            b.handlerThread();
            b.crypto();
            b.keystore();
            if (b.failures.isEmpty()) {
                Log.i(TAG, "J4 background selftest: " + b.checks + " checks passed");
            } else {
                for (String f : b.failures) Log.e(TAG, "J4 background selftest FAILED: " + f);
            }
        }, "selftest").start();
    }

    /** android.database.sqlite: open helper, inserts in a transaction, a cursor crossing windows. */
    private void sqlite() {
        context.deleteDatabase("selftest.db");
        SQLiteOpenHelper helper = new SQLiteOpenHelper(context, "selftest.db", null, 2) {
            @Override
            public void onCreate(SQLiteDatabase db) {
                db.execSQL("CREATE TABLE t (id INTEGER PRIMARY KEY, name TEXT, score REAL, data BLOB)");
            }

            @Override
            public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {}
        };
        SQLiteDatabase db = helper.getWritableDatabase();
        equal("sqlite version", 2, db.getVersion());
        ContentValues v = new ContentValues();
        v.put("name", "Ada");
        v.put("score", 1.5);
        v.put("data", new byte[] {1, 2, 3});
        long id = db.insert("t", null, v);
        check("sqlite insert id", id > 0);
        db.beginTransaction();
        try {
            for (int i = 0; i < 500; i++) db.execSQL("INSERT INTO t (name, score) VALUES (?, ?)", new Object[] {"n" + i, i});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        equal("sqlite count", 501L, DatabaseUtils.queryNumEntries(db, "t"));
        Cursor c = db.query("t", new String[] {"name", "score", "data"}, "id = ?", new String[] {String.valueOf(id)},
                null, null, null);
        check("sqlite row", c.moveToFirst());
        equal("sqlite string", "Ada", c.getString(0));
        equal("sqlite double", 1.5, c.getDouble(1));
        equal("sqlite blob", "[1, 2, 3]", Arrays.toString(c.getBlob(2)));
        c.close();
        // 501 rows of 8 KB are about 4 MB: past one 2 MB CursorWindow, so the cursor refills.
        Cursor all = db.rawQuery("SELECT name, zeroblob(8192) FROM t ORDER BY id", null);
        int n = 0;
        boolean ordered = true;
        while (all.moveToNext()) {
            if (n > 0 && !all.getString(0).equals("n" + (n - 1))) ordered = false;
            n++;
        }
        all.close();
        equal("sqlite rows across windows", 501, n);
        check("sqlite order across windows", ordered);
        SQLiteStatement st = db.compileStatement("SELECT name FROM t WHERE score = ?");
        st.bindDouble(1, 7);
        equal("sqlite statement", "n7", st.simpleQueryForString());
        st.close();
        boolean constraint = false;
        try {
            db.execSQL("INSERT INTO t (id) VALUES (?)", new Object[] {id});
        } catch (SQLiteConstraintException e) {
            constraint = true;
        }
        check("sqlite constraint exception", constraint);
        helper.close();
        context.deleteDatabase("selftest.db");
    }

    /** JCA: the default SecureRandom comes from the light provider; AES/GCM (BouncyCastle) round-trips. */
    private void crypto() {
        try {
            java.security.SecureRandom random = new java.security.SecureRandom();
            check("crypto default SecureRandom is not BouncyCastle", !"BC".equals(random.getProvider().getName()));
            byte[] key = new byte[16];
            byte[] iv = new byte[12];
            random.nextBytes(key);
            random.nextBytes(iv);
            javax.crypto.spec.SecretKeySpec k = new javax.crypto.spec.SecretKeySpec(key, "AES");
            javax.crypto.Cipher enc = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            enc.init(javax.crypto.Cipher.ENCRYPT_MODE, k, new javax.crypto.spec.GCMParameterSpec(128, iv));
            byte[] sealed = enc.doFinal("secret".getBytes("UTF-8"));
            javax.crypto.Cipher dec = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            dec.init(javax.crypto.Cipher.DECRYPT_MODE, k, new javax.crypto.spec.GCMParameterSpec(128, iv));
            equal("crypto AES/GCM round trip", "secret", new String(dec.doFinal(sealed), "UTF-8"));
            equal("crypto SHA-256", 32, java.security.MessageDigest.getInstance("SHA-256").digest(key).length);
            // http: URLs (the http handler is okhttp's): HttpURLConnection, which opening needs no network for.
            check("url http handler", new java.net.URL("http://example.com/").openConnection()
                    instanceof java.net.HttpURLConnection);
            // TLS: the platform's provider and default trust manager, set up without loading the
            // TLS library (this app must not open it: build-j2.sh checks).
            javax.net.ssl.SSLContext tls = javax.net.ssl.SSLContext.getInstance("TLS");
            tls.init(null, null, null);
            javax.net.ssl.TrustManagerFactory tmf = javax.net.ssl.TrustManagerFactory.getInstance(
                    javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
            tmf.init((java.security.KeyStore) null);
            check("tls platform provider and trust manager", "DenizenTLS".equals(tls.getProvider().getName())
                    && tls.getSocketFactory() != null
                    && tmf.getTrustManagers()[0] instanceof javax.net.ssl.X509TrustManager);
        } catch (Exception e) {
            check("crypto: " + e, false);
        }
    }

    /** The Android Keystore: a generated AES key is stored, read back, used and deleted. */
    private void keystore() {
        String alias = "selftest-key";
        try {
            javax.crypto.KeyGenerator generator = javax.crypto.KeyGenerator.getInstance("AES", "AndroidKeyStore");
            generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(alias,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build());
            generator.generateKey();
            java.security.KeyStore store = java.security.KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            check("keystore holds the generated key", store.containsAlias(alias));
            java.security.Key key = store.getKey(alias, null);
            javax.crypto.Cipher enc = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            enc.init(javax.crypto.Cipher.ENCRYPT_MODE, key);
            byte[] sealed = enc.doFinal("kept".getBytes("UTF-8"));
            javax.crypto.Cipher dec = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            dec.init(javax.crypto.Cipher.DECRYPT_MODE, key, new javax.crypto.spec.GCMParameterSpec(128, enc.getIV()));
            equal("keystore key round trip", "kept", new String(dec.doFinal(sealed), "UTF-8"));
            equal("keystore key size", 32, key.getEncoded().length);
            store.deleteEntry(alias);
            check("keystore deletes", !store.containsAlias(alias));
            boolean strongBoxRefused = false;
            try {
                generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(alias + "-sb",
                        android.security.keystore.KeyProperties.PURPOSE_ENCRYPT).setIsStrongBoxBacked(true).build());
                generator.generateKey();
            } catch (android.security.keystore.StrongBoxUnavailableException e) {
                strongBoxRefused = true;
            }
            check("keystore has no StrongBox", strongBoxRefused);
        } catch (Exception e) {
            check("keystore: " + e, false);
        }
    }

    /** A HandlerThread runs posts on its own looper, in time order, and quits. */
    private void handlerThread() {
        HandlerThread thread = new HandlerThread("selftest");
        thread.start();
        Handler handler = new Handler(thread.getLooper());
        final List<String> order = new ArrayList<>();
        final boolean[] onThread = {false};
        final CountDownLatch done = new CountDownLatch(1);
        handler.postDelayed(() -> {
            order.add("late");
            done.countDown();
        }, 60);
        handler.post(() -> {
            onThread[0] = Thread.currentThread() == thread && Looper.myLooper() == thread.getLooper();
            order.add("early");
        });
        boolean ran = false;
        try {
            ran = done.await(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        check("handler thread runs posts on its looper", ran && onThread[0]);
        equal("handler thread order", "[early, late]", order.toString());
        thread.quitSafely();
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        check("handler thread quits", !thread.isAlive());
    }

    private void check(String name, boolean ok) {
        checks++;
        if (!ok) failures.add(name);
    }

    private void equal(String name, Object expected, Object actual) {
        checks++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            failures.add(name + ": expected <" + expected + "> got <" + actual + ">");
        }
    }

    private void uri() {
        Uri u = Uri.parse("https://ann@host.example:8080/a/b%20c?x=1&y=two+words#frag");
        equal("uri scheme", "https", u.getScheme());
        equal("uri host", "host.example", u.getHost());
        equal("uri port", 8080, u.getPort());
        equal("uri user", "ann", u.getUserInfo());
        equal("uri path", "/a/b c", u.getPath());
        equal("uri last segment", "b c", u.getLastPathSegment());
        equal("uri query param", "two words", u.getQueryParameter("y"));
        equal("uri fragment", "frag", u.getFragment());
        Uri mail = Uri.parse("mailto:a@b.example");
        check("uri opaque", mail.isOpaque() && "a@b.example".equals(mail.getSchemeSpecificPart()));
        equal("uri fromFile", "file:///tmp/x%20y", Uri.fromFile(new File("/tmp/x y")).toString());
        Uri built = new Uri.Builder().scheme("https").authority("e.example").appendPath("p q")
                .appendQueryParameter("k", "v&w").build();
        equal("uri builder", "https://e.example/p%20q?k=v%26w", built.toString());
        equal("uri builder round trip", "v&w", built.getQueryParameter("k"));
    }

    private void spans() {
        SpannableStringBuilder b = new SpannableStringBuilder("hello world");
        Object mark = new Object();
        b.setSpan(mark, 6, 11, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.insert(0, ">> ");
        equal("span moves with insert", 9, b.getSpanStart(mark));
        equal("span end moves with insert", 14, b.getSpanEnd(mark));
        b.setFilters(new InputFilter[] {new InputFilter.LengthFilter(16)});
        b.append("123456");
        equal("length filter", ">> hello world12", b.toString());
    }

    private void html() {
        Spanned s = Html.fromHtml("<b>bold</b> &amp; plain", Html.FROM_HTML_MODE_LEGACY);
        equal("html text", "bold & plain", s.toString());
        StyleSpan[] bold = s.getSpans(0, s.length(), StyleSpan.class);
        check("html bold span", bold.length == 1 && s.getSpanStart(bold[0]) == 0 && s.getSpanEnd(bold[0]) == 4);
    }

    private void handlerTokens() {
        Handler h = new Handler(Looper.getMainLooper());
        Object a = new Object();
        Object b = new Object();
        h.sendMessageDelayed(h.obtainMessage(7, a), 60_000);
        h.sendMessageDelayed(h.obtainMessage(7, b), 60_000);
        h.removeCallbacksAndMessages(a);
        check("handler removes only the token's messages", !h.hasMessages(7, a) && h.hasMessages(7, b));
        h.removeCallbacksAndMessages(null);
        check("handler removes all with a null token", !h.hasMessages(7));
    }

    private void weightsInWrapContent() {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int[] widths = {40, 100, 160};
        for (final int w : widths) {
            View v = new Fixed(context, w, 10);
            row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        row.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST));
        equal("weighted row width", 300, row.getMeasuredWidth());
        equal("weighted child shares", 100, row.getChildAt(0).getMeasuredWidth());
        equal("all-match_parent row height", 10, row.getMeasuredHeight());
    }

    /** A view of a fixed natural size (a plain View fills an AT_MOST spec). */
    private static final class Fixed extends View {
        private final int w;
        private final int h;

        Fixed(Context context, int w, int h) {
            super(context);
            this.w = w;
            this.h = h;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec));
        }
    }

    private void radioGroup() {
        RadioGroup g = new RadioGroup(context);
        RadioButton one = new RadioButton(context);
        RadioButton two = new RadioButton(context);
        one.setId(View.generateViewId());
        two.setId(View.generateViewId());
        g.addView(one);
        g.addView(two);
        one.performClick();
        two.performClick();
        check("radio click moves the check", !one.isChecked() && two.isChecked());
        equal("radio checked id", two.getId(), g.getCheckedRadioButtonId());
        two.performClick();
        check("radio click does not uncheck", two.isChecked());
        g.clearCheck();
        equal("radio cleared", -1, g.getCheckedRadioButtonId());
    }

    private void progressLevels() {
        ProgressBar bar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(10);
        bar.setProgress(5);
        Drawable d = bar.getProgressDrawable();
        Drawable progress = d instanceof LayerDrawable ? ((LayerDrawable) d).findDrawableByLayerId(android.R.id.progress) : d;
        check("progress drawable from the theme", progress != null);
        if (progress != null) equal("progress level", 5000, progress.getLevel());
        bar.setProgress(99);
        equal("progress clamps to max", 10, bar.getProgress());
    }

    private void collections() {
        SparseIntArray a = new SparseIntArray();
        a.put(30, 3);
        a.put(10, 1);
        a.put(20, 2);
        check("sparse array sorted keys", a.keyAt(0) == 10 && a.keyAt(2) == 30 && a.get(20) == 2 && a.get(99, -1) == -1);
        LruCache<String, Integer> cache = new LruCache<>(2);
        cache.put("a", 1);
        cache.put("b", 2);
        cache.get("a");
        cache.put("c", 3);
        check("lru evicts the least recently used", cache.get("b") == null && cache.get("a") != null);
    }

    private void listView() {
        List<String> items = new ArrayList<>();
        for (int i = 0; i < 40; i++) items.add("Item " + i);
        ListView list = new ListView(context);
        list.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_list_item_1, items));
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        list.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 400, 300);
        check("list lays out only what fits", list.getChildCount() > 0 && list.getChildCount() < items.size());
        equal("list first row", "Item 0", ((TextView) list.getChildAt(0)).getText().toString());
        list.performItemClick(list.getChildAt(2), 2, 2);
        equal("list single choice", 2, list.getCheckedItemPosition());
        list.setSelection(39);
        list.layout(0, 0, 400, 300);
        equal("list scrolled to the end", 39, list.getLastVisiblePosition());
    }

    private void compoundDrawables() {
        TextView t = new TextView(context);
        t.setPadding(5, 0, 0, 0);
        ColorDrawable icon = new ColorDrawable(0xFF00FF00);
        icon.setBounds(0, 0, 24, 24);
        t.setCompoundDrawables(icon, null, null, null);
        t.setCompoundDrawablePadding(3);
        equal("compound padding", 32, t.getCompoundPaddingLeft());
        check("compound drawables kept", t.getCompoundDrawables()[0] == icon);
    }

    private void themeOverlay() {
        Context overlay = new ContextThemeWrapper(context, android.R.style.ThemeOverlay_Material_ActionBar);
        TypedValue v = new TypedValue();
        check("theme overlay keeps the base theme", overlay.getTheme().resolveAttribute(android.R.attr.windowBackground, v, true));
    }

    private void tableColumns() {
        android.widget.TableLayout table = new android.widget.TableLayout(context);
        int[][] widths = {{30, 80}, {60, 20}};
        for (int[] row : widths) {
            android.widget.TableRow r = new android.widget.TableRow(context);
            for (int w : row) r.addView(new Fixed(context, w, 10));
            table.addView(r);
        }
        table.measure(View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST));
        table.layout(0, 0, table.getMeasuredWidth(), table.getMeasuredHeight());
        android.widget.TableRow second = (android.widget.TableRow) table.getChildAt(1);
        equal("table column 0 is its widest cell", 60, second.getChildAt(0).getWidth());
        equal("table column 1 starts after column 0", 60, second.getChildAt(1).getLeft());
        equal("table width is the column sum", 140, table.getMeasuredWidth());
    }

    /** Cells with layout_weight share a row's spare width, as in BmiCalc's table header. */
    private void tableWeightedCells() {
        android.widget.TableLayout table = new android.widget.TableLayout(context);
        android.widget.TableRow row = new android.widget.TableRow(context);
        for (int w : new int[] {30, 80}) {
            row.addView(new Fixed(context, w, 10), new android.widget.TableRow.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        table.addView(row);
        table.measure(View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST));
        table.layout(0, 0, table.getMeasuredWidth(), table.getMeasuredHeight());
        equal("weighted cell takes its column plus an equal share", 30 + 95, row.getChildAt(0).getWidth());
        equal("next weighted cell starts after it", 125, row.getChildAt(1).getLeft());
        equal("weighted cells fill the row", 300, row.getChildAt(1).getRight());
    }

    private static MotionEvent touch(int action, long down, long t, float x, float y) {
        return MotionEvent.obtain(down, t, action, x, y, 0);
    }

    /** A steady drag of 10 px every 10 ms is 1000 px/s along x and none along y. */
    private void velocityTracker() {
        android.view.VelocityTracker vt = android.view.VelocityTracker.obtain();
        vt.addMovement(touch(MotionEvent.ACTION_DOWN, 1000, 1000, 0, 50));
        for (int i = 1; i <= 5; i++) vt.addMovement(touch(MotionEvent.ACTION_MOVE, 1000, 1000 + 10 * i, 10 * i, 50));
        vt.computeCurrentVelocity(1000);
        check("velocity along x is 1000 px/s", Math.abs(vt.getXVelocity() - 1000) < 1);
        check("no velocity along y", Math.abs(vt.getYVelocity()) < 1);
        vt.computeCurrentVelocity(1000, 400);
        check("velocity is clamped to the maximum", Math.abs(vt.getXVelocity() - 400) < 1);
        vt.recycle();
    }

    /** A fast upward drag is a fling with negative y velocity; a press and release in place is a tap. */
    private void gestureDetector() {
        final float[] fling = new float[2];
        final int[] taps = new int[1];
        android.view.GestureDetector gd = new android.view.GestureDetector(context,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                        fling[0] = vx;
                        fling[1] = vy;
                        return true;
                    }

                    @Override
                    public boolean onSingleTapUp(MotionEvent e) {
                        taps[0]++;
                        return true;
                    }
                });
        long t = android.os.SystemClock.uptimeMillis();
        gd.onTouchEvent(touch(MotionEvent.ACTION_DOWN, t, t, 100, 600));
        for (int i = 1; i <= 5; i++) gd.onTouchEvent(touch(MotionEvent.ACTION_MOVE, t, t + 10 * i, 100, 600 - 40 * i));
        gd.onTouchEvent(touch(MotionEvent.ACTION_UP, t, t + 50, 100, 400));
        check("an upward drag flings upward", fling[1] < -1000 && Math.abs(fling[0]) < 1);
        check("a fling is not a tap", taps[0] == 0);
        gd.onTouchEvent(touch(MotionEvent.ACTION_DOWN, t + 1000, t + 1000, 50, 50));
        gd.onTouchEvent(touch(MotionEvent.ACTION_UP, t + 1000, t + 1050, 51, 50));
        equal("a press and release in place is one tap", 1, taps[0]);
    }

    /** offsetDescendantRectToMyCoords adds each ancestor's position up to the group. */
    private void descendantRects() {
        FrameLayout outer = new FrameLayout(context);
        FrameLayout inner = new FrameLayout(context);
        View leaf = new Fixed(context, 5, 5);
        inner.addView(leaf);
        outer.addView(inner);
        outer.measure(View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY));
        outer.layout(0, 0, 200, 200);
        inner.layout(10, 20, 110, 120);
        leaf.layout(3, 4, 8, 9);
        android.graphics.Rect r = new android.graphics.Rect(0, 0, 5, 5);
        outer.offsetDescendantRectToMyCoords(leaf, r);
        equal("descendant rect in the group's coordinates", new android.graphics.Rect(13, 24, 18, 29), r);
        outer.offsetRectIntoDescendantCoords(leaf, r);
        equal("and back into the descendant's", new android.graphics.Rect(0, 0, 5, 5), r);
    }

    /** FocusFinder: down from the first of three stacked focusable views is the second. */
    private void focusFinder() {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        View[] views = new View[3];
        for (int i = 0; i < 3; i++) {
            views[i] = new Fixed(context, 50, 20);
            views[i].setFocusable(true);
            column.addView(views[i]);
        }
        column.measure(View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
        column.layout(0, 0, 100, 100);
        android.view.FocusFinder ff = android.view.FocusFinder.getInstance();
        check("focus moves down to the next view", ff.findNextFocus(column, views[0], View.FOCUS_DOWN) == views[1]);
        check("focus moves up to the previous view", ff.findNextFocus(column, views[2], View.FOCUS_UP) == views[1]);
        check("nothing below the last view", ff.findNextFocus(column, views[2], View.FOCUS_DOWN) == null);
        check("forward follows tree order", ff.findNextFocus(column, views[1], View.FOCUS_FORWARD) == views[2]);
    }

    /** AsyncTask runs doInBackground on a pool thread; get() waits for its result. */
    private void asyncTask() {
        final Thread main = Thread.currentThread();
        android.os.AsyncTask<Integer, Void, Integer> task = new android.os.AsyncTask<Integer, Void, Integer>() {
            @Override
            protected Integer doInBackground(Integer... values) {
                return Thread.currentThread() == main ? -1 : values[0] * 2;
            }
        };
        Integer result;
        try {
            result = task.execute(21).get(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            result = null;
        }
        equal("AsyncTask computes off the main thread", 42, result);
    }

    private void layerGravity() {
        ColorDrawable fill = new ColorDrawable(0xFF0000FF);
        ColorDrawable arrow = new ColorDrawable(0xFFFF0000);
        LayerDrawable layers = new LayerDrawable(new Drawable[] {fill, arrow});
        layers.setLayerGravity(1, android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL);
        layers.setLayerSize(1, 24, 10);
        layers.setPadding(0, 0, 48, 0);
        layers.setBounds(0, 0, 200, 50);
        equal("layer with gravity END sits at the end", new android.graphics.Rect(176, 20, 200, 30), arrow.getBounds());
        equal("layer without gravity fills", new android.graphics.Rect(0, 0, 200, 50), fill.getBounds());
        android.graphics.Rect pad = new android.graphics.Rect();
        layers.getPadding(pad);
        equal("explicit layer-list padding", 48, pad.right);
    }

    private void multiplyTint() {
        android.graphics.Bitmap src = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888);
        src.eraseColor(0xFF808080);
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(context.getResources(), src);
        d.setTint(0xFFFF0000);
        d.setTintMode(android.graphics.PorterDuff.Mode.MULTIPLY);
        android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 4, 4);
        d.draw(new android.graphics.Canvas(out));
        int p = out.getPixel(2, 2);
        check("multiply tint keeps red, zeroes green and blue: " + Integer.toHexString(p),
                Math.abs(((p >> 16) & 0xff) - 0x80) <= 2 && (p & 0xffff) == 0 && (p >>> 24) == 0xff);
    }

    private void inflaterClones() {
        android.view.LayoutInflater base = android.view.LayoutInflater.from(context).cloneInContext(context);
        final List<String> asked = new ArrayList<>();
        base.setFactory2(new android.view.LayoutInflater.Factory2() {
            @Override public View onCreateView(View parent, String name, Context c, android.util.AttributeSet a) { asked.add("first"); return null; }
            @Override public View onCreateView(String name, Context c, android.util.AttributeSet a) { return null; }
        });
        android.view.LayoutInflater clone = base.cloneInContext(context);
        clone.setFactory2(new android.view.LayoutInflater.Factory2() {
            @Override public View onCreateView(View parent, String name, Context c, android.util.AttributeSet a) { asked.add("second"); return null; }
            @Override public View onCreateView(String name, Context c, android.util.AttributeSet a) { return null; }
        });
        clone.inflate(R.layout.second, new android.widget.FrameLayout(context), false);
        check("a clone's own factory is asked before the inherited one",
                asked.size() >= 2 && "second".equals(asked.get(0)) && "first".equals(asked.get(1)));
    }

    private void calendar() {
        android.widget.CalendarView cal = new android.widget.CalendarView(context);
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2024, java.util.Calendar.FEBRUARY, 29, 12, 0, 0);
        cal.setDate(c.getTimeInMillis());
        equal("calendar keeps its date", c.getTimeInMillis(), cal.getDate());
        cal.setMaxDate(c.getTimeInMillis() - 86_400_000L);
        check("calendar clamps to its max date", cal.getDate() <= cal.getMaxDate());
    }
}

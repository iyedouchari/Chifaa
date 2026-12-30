package com.example.chifaa;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import androidx.core.graphics.ColorUtils;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import com.example.chifaa.data.*;
import org.json.*;
import java.util.*;
import static com.example.chifaa.data.PatientRepository.rows;
import static com.example.chifaa.Json.*;

import android.content.res.Configuration;
import androidx.room.Room;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import java.util.concurrent.*;
import java.util.function.Consumer;

public final class MainActivity extends ComponentActivity {
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final ChifaaApi api = new ChifaaApi();
    private final Handler timer = new Handler(Looper.getMainLooper());
    private long expiresAt;
    private final Runnable expiry = this::exit;
    private SessionStore store;
    private PublicCache db;
    PatientRepository repository;
    String token = "", area = "";
    LinearLayout content, tabs;
    ScrollView scroll;
    Context local;
    boolean ar, busy;
    private Runnable back;
    private final OnBackPressedCallback navigation = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() {
            if (!busy && back != null) back.run();
        }
    };
    private android.net.ConnectivityManager.NetworkCallback observer;

    void reconnect(Runnable reload) {
        unobserve();
        android.net.ConnectivityManager manager = getSystemService(android.net.ConnectivityManager.class);
        if (manager == null) return;
        observer = new android.net.ConnectivityManager.NetworkCallback() {
            boolean lost = manager.getActiveNetwork() == null;
            @Override public void onLost(android.net.Network network) { lost = true; }
            @Override public void onAvailable(android.net.Network network) {
                if (lost) runOnUiThread(() -> {
                    if (observer == this && !busy) reload.run();
                });
                lost = false;
            }
        };
        manager.registerDefaultNetworkCallback(observer);
    }

    private void unobserve() {
        if (observer == null) return;
        getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(observer);
        observer = null;
    }
    private int generation;
    PatientGraph patient;
    StaffGraph staff;
    Privacy exporter;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        accent = getColor(R.color.berry);
        getOnBackPressedDispatcher().addCallback(this, navigation);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_main);
        content = findViewById(R.id.content);
        tabs = findViewById(R.id.tabs);
        scroll = findViewById(R.id.scroll);
        findViewById(R.id.shell).setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        db = Room.databaseBuilder(getApplicationContext(), PublicCache.class, "chifaa-public").build();
        repository = new PatientRepository(api, db.documents());
        store = new SessionStore(this);
        locale("");
        SessionStore.Session session = store.read();
        if (session == null) welcome();
        else {
            activate(session);
            if (area.equals("patient")) patient = new PatientGraph(this, false);
            else staff = new StaffGraph(this);
        }
    }

    void locale(String language) {
        ar = language.isEmpty() ? Locale.getDefault().getLanguage().equals("ar")
                : language.equals("MSA") || language.equals("Darija");
        Configuration config = new Configuration(getResources().getConfiguration());
        config.setLocale(ar ? Locale.forLanguageTag("ar") : Locale.FRENCH);
        local = createConfigurationContext(config);
        findViewById(R.id.shell).setLayoutDirection(config.getLayoutDirection());
    }

    private void activate(SessionStore.Session session) {
        area = session.area;
        token = session.token;
        timer.removeCallbacks(expiry);
        expiresAt = session.expires;
        timer.postDelayed(expiry, Math.max(0, expiresAt - System.currentTimeMillis()));
    }

    void authenticate(String section, String access) throws Exception {
        SessionStore.Session session = new SessionStore.Session(section, access);
        store.save(session);
        activate(session);
    }

    void welcome() {
        page(null);
        content.setGravity(Gravity.CENTER_VERTICAL);
        View view = add(content, R.layout.welcome);
        View hero = view.findViewById(R.id.hero);
        hero.setBackground(round(Color.WHITE, 18));
        hero.setClipToOutline(true);
        Button register = view.findViewById(R.id.register);
        Button login = view.findViewById(R.id.login);
        button(register, true, () -> patient = new PatientGraph(this, true));
        button(login, false, () -> patient = new PatientGraph(this, false));
        register.setMinHeight(px(R.dimen.large_button));
        login.setMinHeight(px(R.dimen.large_button));
        view.findViewById(R.id.staff).setOnClickListener(v -> {
            if (!busy) staff = new StaffGraph(this);
        });
    }

    void revoke(String access, boolean team) {
        io.execute(() -> {
            try { api.request(team ? "/staff/logout" : "/auth/logout", "POST", json(), access); }
            catch (Exception ignored) { /* Local logout must also work offline. */ }
        });
    }

    void logout() {
        if (!token.isEmpty()) revoke(token, !area.equals("patient"));
        exit();
    }

    void exit() {
        generation++;
        progress(false);
        timer.removeCallbacks(expiry);
        store.clear();
        token = area = "";
        patient = null;
        exporter = null;
        staff = null;
        accent = getColor(R.color.berry);
        locale("");
        welcome();
    }

    @Override protected void onResume() {
        super.onResume();
        // Handler delays pause during deep sleep. Recheck the persisted deadline on return.
        if (!token.isEmpty() && System.currentTimeMillis() >= expiresAt) exit();
    }

    @Override protected void onDestroy() {
        generation++;
        timer.removeCallbacksAndMessages(null);
        io.execute(db::close);
        io.shutdown();
        unobserve();
        super.onDestroy();
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == 71 && exporter != null) {
            if (result == RESULT_OK && data != null && data.getData() != null) exporter.write(data.getData());
            else {
                exporter.payload = null;
                exporter = null;
            }
        }
    }

    interface Task<T> { T run() throws Exception; }

    <T> void run(Task<T> work, Consumer<T> success) {
        run(work, success, this::failure);
    }

    <T> void run(Task<T> work, Consumer<T> success, Consumer<Exception> failure) {
        if (busy) return;
        int owner = generation;
        progress(true);
        io.execute(() -> {
            try {
                T result = work.run();
                runOnUiThread(() -> {
                    if (owner != generation) return;
                    progress(false);
                    success.accept(result);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (owner != generation) return;
                    progress(false);
                    failure.accept(e);
                });
            }
        });
    }

    void progress(boolean show) {
        busy = show;
        navigation.setEnabled(show || back != null);
        findViewById(R.id.progress).setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
    }

    void failure(Exception e) {
        String code = e instanceof ChifaaApi.ApiFailure ? e.getMessage() : "";
        if (code.equals("AUTH_REQUIRED") || code.equals("ACCOUNT_UNAVAILABLE") || code.equals("STAFF_AUTH_REQUIRED")) {
            exit();
            notice(s(R.string.error_session));
        } else if (patient != null) patient.failure(code);
        else notice(code.isEmpty() ? "Connexion impossible. Vérifiez le réseau." : code);
    }

    void notice(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }

    void page(Runnable previous) {
        page(previous, R.dimen.page_margin, R.dimen.page_vertical, R.dimen.page_vertical);
    }

    void page(Runnable previous, int side, int top, int bottom) {
        content.setPaddingRelative(px(side), px(top), px(side), px(bottom));
        unobserve();
        back = previous;
        navigation.setEnabled(busy || previous != null);
        content.removeAllViews();
        content.setGravity(Gravity.TOP);
        tabs.removeAllViews();
        tabs.setVisibility(View.GONE);
        scroll.scrollTo(0, 0);
        getWindow().getDecorView().clearFocus();
    }

    void bottom() { scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); }
    String s(int id, Object... args) { return local.getString(id, args); }
    String[] array(int id) { return local.getResources().getStringArray(id); }
    int px(@androidx.annotation.DimenRes int id) {
        return getResources().getDimensionPixelSize(id);
    }

    void font(TextView text, @androidx.annotation.DimenRes int id) {
        text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(id));
    }

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    int accent;
    static final int ROSE = 0xffb51150, BLUSH = 0xfffbe0ea, INK = 0xff392630;

    GradientDrawable round(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    <T extends View> T add(ViewGroup parent, int layout) {
        T view = (T) LayoutInflater.from(local).inflate(layout, parent, false);
        parent.addView(view);
        return view;
    }

    LinearLayout panel() { return add(content, R.layout.panel); }
    LinearLayout line(ViewGroup group) { return add(group, R.layout.line); }

    void weight(View view) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.width = 0;
        params.weight = 1;
        view.setLayoutParams(params);
    }

    TextView text(ViewGroup group, String value) {
        TextView label = add(group, R.layout.label);
        label.setText(value);
        return label;
    }

    TextView text(String value) { return text(content, value); }
    TextView title(ViewGroup group, String value, @androidx.annotation.DimenRes int size) {
        TextView label = text(group, value);
        font(label, size);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(INK);
        return label;
    }
    void heading(String value) { title(content, value, R.dimen.page_title); }

    void button(Button button, boolean primary, Runnable action) {
        button.setAllCaps(false);
        button.setMinHeight(px(R.dimen.button_height));
        button.setMinimumHeight(px(R.dimen.button_height));
        font(button, R.dimen.button_text);
        // Material buttons retain their platform shadow even with a custom background.
        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setTranslationZ(0);
        button.setBackgroundTintList(null);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(px(R.dimen.action_corner));
        shape.setColor(primary ? accent : Color.WHITE);
        if (!primary) {
            int edge = ColorUtils.blendARGB(accent, Color.WHITE, 0.67f);
            shape.setStroke(px(R.dimen.control_border), edge);
        }
        int ripple = ColorUtils.setAlphaComponent(primary ? Color.WHITE : accent, 32);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), shape, null));
        button.setTextColor(primary ? Color.WHITE : accent);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setLetterSpacing(0);
        button.setOnClickListener(v -> { if (!busy) action.run(); });
    }

    Button action(ViewGroup group, String label, boolean primary, Runnable click) {
        Button button = add(group, R.layout.action);
        button.setText(label);
        button(button, primary, click);
        return button;
    }

    Button go(String label, Runnable click) { return action(content, label, true, click); }
    Button link(String label, Runnable click) { return action(content, label, false, click); }
    void back(Runnable click) {
        link((ar ? "→  " : "←  ") + s(R.string.back), click).setContentDescription(s(R.string.back));
    }

    EditText field(ViewGroup group, String label, String value) {
        EditText input = add(group, R.layout.input);
        input.setHint(label);
        input.setText(value);
        input.setSingleLine(true);
        return input;
    }

    void watch(EditText input, Runnable change) {
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            public void afterTextChanged(Editable s) { change.run(); }
        });
    }

    CheckBox check(ViewGroup group, String label, boolean checked) {
        CheckBox box = add(group, R.layout.option);
        box.setText(label);
        box.setChecked(checked);
        return box;
    }

    Button choice(ViewGroup group, String label, String[] keys, String[] labels,
                  String current, Consumer<String> select) {
        title(group, label, R.dimen.secondary);
        int i = Arrays.asList(keys).indexOf(current);
        Button option = action(group, i >= 0 && i < labels.length ? labels[i] : label, false, () ->
            new AlertDialog.Builder(this).setTitle(label).setItems(labels, (dialog, index) -> {
                Button button = (Button) group.findViewWithTag(keys);
                if (button != null) button.setText(labels[index]);
                select.accept(keys[index]);
            }).show());
        option.setContentDescription(label);
        option.setTag(keys);
        return option;
    }

    void confirm(String message, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(message)
                .setNegativeButton(s(R.string.cancel), null)
                .setPositiveButton(s(R.string.confirm), (dialog, which) -> yes.run()).show();
    }
}

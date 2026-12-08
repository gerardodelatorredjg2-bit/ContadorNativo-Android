package com.elieser.cajastock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Interfaz Android nativa. No contiene WebView ni depende de servicios externos.
 * La información se conserva en SQLite dentro del almacenamiento privado de la app.
 */
public class MainActivity extends Activity {
    private static final String PREFS = "caja_stock_preferences";
    private static final String PREF_ONBOARDING_DONE = "onboarding_complete";
    private static final int EXPORT_REQUEST = 811;
    private static final String HOME = "home";
    private static final String INVENTORY = "inventory";
    private static final String SALES = "sales";
    private static final String PURCHASES = "purchases";
    private static final String CASH = "cash";
    private static final String HISTORY = "history";
    private static final String SETTINGS = "settings";
    private static final String MORE = "more";
    private static final String HELP = "help";

    private AppDatabase database;
    private LinearLayout root;
    private LinearLayout page;
    private LinearLayout navigation;
    private String currentTab = HOME;
    private boolean darkMode = true;
    private boolean onboardingActive;
    private int onboardingStep;
    private String pendingExport = "";
    private String pendingExportName = "cierre_turno.txt";
    private TextView activeCashGrand;
    private final List<AppDatabase.SaleLineInput> saleCart = new ArrayList<>();
    private final List<AppDatabase.PurchaseLineInput> purchaseCart = new ArrayList<>();

    private interface TextAction { void accept(String value); }

    private final DecimalFormat numberFormat = new DecimalFormat("#,##0.##");
    private final DecimalFormat moneyFormat = new DecimalFormat("$#,##0.##");

    private int backgroundColor() { return darkMode ? 0xFF101A18 : 0xFFF3F7F5; }
    private int surfaceColor() { return darkMode ? 0xFF1B2925 : 0xFFFFFFFF; }
    private int surfaceAltColor() { return darkMode ? 0xFF223630 : 0xFFEAF3EF; }
    private int textColor() { return darkMode ? 0xFFEAF4EF : 0xFF172D27; }
    private int mutedColor() { return darkMode ? 0xFFA5B9B0 : 0xFF667A72; }
    private int borderColor() { return darkMode ? 0xFF354A42 : 0xFFDCE8E2; }
    private int primaryColor() { return darkMode ? 0xFF52D2B0 : 0xFF137C68; }
    private int accentTextColor() { return darkMode ? 0xFF9BE7D0 : 0xFF0D6555; }
    private int dangerColor() { return darkMode ? 0xFFFF9A91 : 0xFFB43D36; }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        database = new AppDatabase(this);
        database.ensureOpenShift();
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        darkMode = prefs.getBoolean("dark_mode", true);
        onboardingActive = !prefs.getBoolean(PREF_ONBOARDING_DONE, false);
        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getString("current_tab", HOME);
            onboardingStep = savedInstanceState.getInt("onboarding_step", 0);
            if (!prefs.getBoolean(PREF_ONBOARDING_DONE, false)) {
                onboardingActive = savedInstanceState.getBoolean("onboarding_active", true);
            }
            restoreCarts(savedInstanceState);
        }
        buildShell();
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("current_tab", currentTab);
        outState.putInt("onboarding_step", onboardingStep);
        outState.putBoolean("onboarding_active", onboardingActive);
        saveCarts(outState);
    }

    private void saveCarts(Bundle outState) {
        long[] saleIds = new long[saleCart.size()];
        double[] saleQty = new double[saleCart.size()];
        double[] salePrices = new double[saleCart.size()];
        for (int i = 0; i < saleCart.size(); i++) {
            AppDatabase.SaleLineInput line = saleCart.get(i);
            saleIds[i] = line.productId;
            saleQty[i] = line.quantity;
            salePrices[i] = line.unitPrice;
        }
        outState.putLongArray("state_sale_ids", saleIds);
        outState.putDoubleArray("state_sale_qty", saleQty);
        outState.putDoubleArray("state_sale_prices", salePrices);

        long[] purchaseIds = new long[purchaseCart.size()];
        double[] purchaseQty = new double[purchaseCart.size()];
        double[] purchaseCosts = new double[purchaseCart.size()];
        for (int i = 0; i < purchaseCart.size(); i++) {
            AppDatabase.PurchaseLineInput line = purchaseCart.get(i);
            purchaseIds[i] = line.productId;
            purchaseQty[i] = line.quantity;
            purchaseCosts[i] = line.unitCost;
        }
        outState.putLongArray("state_purchase_ids", purchaseIds);
        outState.putDoubleArray("state_purchase_qty", purchaseQty);
        outState.putDoubleArray("state_purchase_costs", purchaseCosts);
    }

    private void restoreCarts(Bundle state) {
        long[] saleIds = state.getLongArray("state_sale_ids");
        double[] saleQty = state.getDoubleArray("state_sale_qty");
        double[] salePrices = state.getDoubleArray("state_sale_prices");
        if (saleIds != null && saleQty != null && salePrices != null) {
            int count = Math.min(saleIds.length, Math.min(saleQty.length, salePrices.length));
            for (int i = 0; i < count; i++) {
                if (database.getProduct(saleIds[i]) != null && saleQty[i] > 0 && salePrices[i] >= 0) {
                    saleCart.add(new AppDatabase.SaleLineInput(saleIds[i], saleQty[i], salePrices[i]));
                }
            }
        }

        long[] purchaseIds = state.getLongArray("state_purchase_ids");
        double[] purchaseQty = state.getDoubleArray("state_purchase_qty");
        double[] purchaseCosts = state.getDoubleArray("state_purchase_costs");
        if (purchaseIds != null && purchaseQty != null && purchaseCosts != null) {
            int count = Math.min(purchaseIds.length, Math.min(purchaseQty.length, purchaseCosts.length));
            for (int i = 0; i < count; i++) {
                if (database.getProduct(purchaseIds[i]) != null && purchaseQty[i] > 0 && purchaseCosts[i] >= 0) {
                    purchaseCart.add(new AppDatabase.PurchaseLineInput(purchaseIds[i], purchaseQty[i], purchaseCosts[i]));
                }
            }
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!onboardingActive && event.isCtrlPressed() && !(getCurrentFocus() instanceof EditText)) {
            String target = null;
            if (keyCode == KeyEvent.KEYCODE_1) target = HOME;
            else if (keyCode == KeyEvent.KEYCODE_2) target = SALES;
            else if (keyCode == KeyEvent.KEYCODE_3) target = PURCHASES;
            else if (keyCode == KeyEvent.KEYCODE_4) target = INVENTORY;
            else if (keyCode == KeyEvent.KEYCODE_5) target = MORE;
            if (target != null) {
                currentTab = target;
                render();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private LinearLayout vertical() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private LinearLayout horizontal() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        return h;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private void buildShell() {
        if (Build.VERSION.SDK_INT >= 21) {
            Window w = getWindow();
            w.setStatusBarColor(darkMode ? 0xFF0B1412 : 0xFFEAF2EE);
            w.setNavigationBarColor(darkMode ? 0xFF0B1412 : 0xFFFFFFFF);
            if (Build.VERSION.SDK_INT >= 23) {
                w.getDecorView().setSystemUiVisibility(darkMode ? 0 :
                        (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0)));
            }
        }

        root = vertical();
        root.setBackgroundColor(backgroundColor());
        root.setPadding(dp(16), dp(10), dp(16), dp(8));
        setContentView(root);

        LinearLayout top = horizontal();
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_brand);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        top.addView(logo, lp(48, 48));

        LinearLayout brand = vertical();
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(0, -2, 1);
        brandLp.leftMargin = dp(11);
        top.addView(brand, brandLp);
        brand.addView(label("Caja & Stock", 18, textColor(), true));
        TextView sub = label("CONTROL DE TURNO E INVENTARIO", 9, mutedColor(), true);
        sub.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams subLp = lp(-1, -2);
        subLp.topMargin = dp(3);
        brand.addView(sub, subLp);

        TextView theme = label(darkMode ? "☼" : "◐", 23, primaryColor(), true);
        theme.setGravity(Gravity.CENTER);
        theme.setBackground(shape(surfaceColor(), borderColor(), 14));
        theme.setOnClickListener(v -> {
            darkMode = !darkMode;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("dark_mode", darkMode).apply();
            buildShell();
            render();
        });
        top.addView(theme, lp(46, 42));
        root.addView(top, lp(-1, 52));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.setClipToPadding(false);
        FrameLayout pageFrame = new FrameLayout(this);
        pageFrame.setForegroundGravity(Gravity.CENTER_HORIZONTAL);
        page = vertical();
        page.setPadding(0, dp(15), 0, dp(18));
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        int contentWidth = screenWidthDp >= 820 ? dp(760) : -1;
        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                contentWidth, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        pageFrame.addView(page, contentLp);
        scroll.addView(pageFrame, new ScrollView.LayoutParams(-1, -2));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, 0, 1);
        scrollLp.topMargin = dp(2);
        root.addView(scroll, scrollLp);

        navigation = horizontal();
        navigation.setPadding(dp(5), dp(5), dp(5), dp(5));
        navigation.setBackground(shape(surfaceColor(), borderColor(), 18));
        LinearLayout.LayoutParams navLp = lp(-1, 62);
        navLp.topMargin = dp(8);
        root.addView(navigation, navLp);
        renderNavigation();
    }

    private void renderNavigation() {
        if (navigation == null) return;
        navigation.removeAllViews();
        addNavItem("⌂", "Inicio", HOME);
        addNavItem("$", "Ventas", SALES);
        addNavItem("＋", "Compras", PURCHASES);
        addNavItem("▤", "Stock", INVENTORY);
        addNavItem("•••", "Más", MORE);
    }

    private void addNavItem(String icon, String title, String key) {
        LinearLayout item = vertical();
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(2), dp(3), dp(2), dp(2));
        boolean active = currentTab.equals(key) ||
                (MORE.equals(key) && (CASH.equals(currentTab) || HISTORY.equals(currentTab) ||
                        SETTINGS.equals(currentTab) || HELP.equals(currentTab)));
        item.setBackground(shape(active ? surfaceAltColor() : surfaceColor(), 0, 13));
        TextView i = label(icon, 19, active ? primaryColor() : mutedColor(), true);
        i.setGravity(Gravity.CENTER);
        item.addView(i);
        TextView t = label(title, 10, active ? accentTextColor() : mutedColor(), active);
        t.setGravity(Gravity.CENTER);
        item.addView(t);
        item.setOnClickListener(v -> {
            currentTab = key;
            render();
        });
        navigation.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private void render() {
        page.removeAllViews();
        if (onboardingActive) {
            renderOnboarding();
            navigation.setVisibility(View.GONE);
            return;
        }
        navigation.setVisibility(View.VISIBLE);
        if (HOME.equals(currentTab)) renderHome();
        else if (SALES.equals(currentTab)) renderSales();
        else if (PURCHASES.equals(currentTab)) renderPurchases();
        else if (INVENTORY.equals(currentTab)) renderInventory();
        else if (CASH.equals(currentTab)) renderCash();
        else if (HISTORY.equals(currentTab)) renderHistory();
        else if (MORE.equals(currentTab)) renderMore();
        else if (HELP.equals(currentTab)) renderHelp();
        else renderSettings();
        renderNavigation();
    }

    private void renderOnboarding() {
        LinearLayout topRow = horizontal();
        TextView progress = label("GUÍA DE INICIO  ·  " + (onboardingStep + 1) + " DE 7",
                10, mutedColor(), true);
        topRow.addView(progress, new LinearLayout.LayoutParams(0, -2, 1));
        Button skip = actionButton("Saltar", false, true);
        topRow.addView(skip, lp(-2, 38));
        skip.setOnClickListener(v -> confirmSkipOnboarding());
        page.addView(topRow, lp(-1, -2));

        TextView title = label(onboardingStep == 0 ? "¡Bienvenido a Caja & Stock!" : onboardingTitle(onboardingStep),
                25, textColor(), true);
        LinearLayout.LayoutParams titleLp = lp(-1, -2);
        titleLp.topMargin = dp(18);
        page.addView(title, titleLp);

        TextView subtitle = label(onboardingStep == 0
                ? "Te mostraremos lo esencial para empezar a controlar tu negocio."
                : "Paso " + onboardingStep + " de 6 · Puedes avanzar a tu ritmo.",
                13, mutedColor(), false);
        LinearLayout.LayoutParams subtitleLp = lp(-1, -2);
        subtitleLp.topMargin = dp(6);
        page.addView(subtitle, subtitleLp);

        LinearLayout stepCard = card();
        TextView icon = label(onboardingIcon(onboardingStep), 34, primaryColor(), true);
        LinearLayout.LayoutParams iconLp = lp(-1, 48);
        iconLp.topMargin = dp(6);
        stepCard.addView(icon, iconLp);
        icon.setGravity(Gravity.CENTER);
        TextView detail = label(onboardingBody(onboardingStep), 15, textColor(), false);
        detail.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams detailLp = lp(-1, -2);
        detailLp.topMargin = dp(12);
        stepCard.addView(detail, detailLp);
        addCard(stepCard, 16);

        LinearLayout reminder = card();
        reminder.addView(label("Recuerda", 13, accentTextColor(), true));
        reminder.addView(label("También puedes consultar Más → Ayuda cuando lo necesites. El tutorial solo se muestra en esta primera configuración.",
                12, mutedColor(), false));
        addCard(reminder, 12);

        LinearLayout actions = horizontal();
        Button back = actionButton("Anterior", false, true);
        back.setEnabled(onboardingStep > 0);
        Button next = actionButton(onboardingStep == 6 ? "Empezar" : "Siguiente", true, false);
        actions.addView(back, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(0, dp(48), 1);
        nextLp.leftMargin = dp(8);
        actions.addView(next, nextLp);
        LinearLayout.LayoutParams actionsLp = lp(-1, -2);
        actionsLp.topMargin = dp(12);
        page.addView(actions, actionsLp);
        back.setOnClickListener(v -> {
            if (onboardingStep > 0) {
                onboardingStep--;
                render();
            }
        });
        next.setOnClickListener(v -> {
            if (onboardingStep < 6) {
                onboardingStep++;
                render();
            } else {
                finishOnboarding();
            }
        });
    }

    private String onboardingTitle(int step) {
        switch (step) {
            case 1: return "1. Registra tus productos";
            case 2: return "2. Añade tus compras";
            case 3: return "3. Registra tus ventas";
            case 4: return "4. Controla la caja";
            case 5: return "5. Mantén el stock al día";
            default: return "6. Cierra y revisa tu turno";
        }
    }

    private String onboardingIcon(int step) {
        switch (step) {
            case 0: return "▣";
            case 1: return "▤";
            case 2: return "＋";
            case 3: return "$";
            case 4: return "◉";
            case 5: return "✓";
            default: return "◷";
        }
    }

    private String onboardingBody(int step) {
        switch (step) {
            case 0:
                return "¡Hola! Esta guía te enseñará a usar Caja & Stock. La aplicación guarda los datos en este dispositivo y no necesita una cuenta ni conexión a Internet para trabajar.";
            case 1:
                return "En Stock pulsa Añadir producto. Registra nombre, unidad, precio de venta, coste de compra y existencia inicial. Usa una sola ficha por producto: las compras y ventas se conectan a esa ficha.";
            case 2:
                return "En Compras busca el producto, indica cuántas unidades recibiste y cuánto costó cada una. Elige si pagaste en efectivo, por transferencia o si quedó pendiente. Al confirmar, el stock aumenta automáticamente.";
            case 3:
                return "En Ventas añade los productos y las cantidades. Revisa el total y selecciona Efectivo o Transferencia. No escribas importes de pago: la aplicación registra todo el total en el método elegido y descuenta el stock al confirmar.";
            case 4:
                return "En Más → Caja cuenta los billetes y monedas que tienes físicamente. Las transferencias de las ventas registradas se suman solas. Registra por separado pagos a proveedores y gastos como transporte o electricidad.";
            case 5:
                return "En Stock puedes registrar mermas cuando algo se rompe o se pierde, entradas adicionales y conteos físicos. No registres como merma algo que ya descontaste mediante una venta.";
            default:
                return "Al terminar el turno revisa el efectivo, transferencias, ventas, compras, pagos a proveedores y gastos. Cierra para guardar el informe. Después encontrarás los cierres anteriores en Más → Turnos e informes.";
        }
    }

    private void confirmSkipOnboarding() {
        new AlertDialog.Builder(this)
                .setTitle("¿Saltar el tutorial?")
                .setMessage("La guía de bienvenida no volverá a mostrarse automáticamente. Podrás consultar Más → Ayuda cuando quieras. ¿Quieres saltarla?")
                .setNegativeButton("Seguir tutorial", null)
                .setPositiveButton("Sí, saltar", (dialog, which) -> finishOnboarding())
                .show();
    }

    private void finishOnboarding() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(PREF_ONBOARDING_DONE, true).apply();
        onboardingActive = false;
        currentTab = HOME;
        render();
        Toast.makeText(this, "¡Bienvenido! Ya puedes empezar a usar Caja & Stock.", Toast.LENGTH_LONG).show();
    }

    private void heading(String title, String subtitle) {
        page.addView(label(title, 25, textColor(), true), lp(-1, -2));
        TextView hint = label(subtitle, 13, mutedColor(), false);
        LinearLayout.LayoutParams p = lp(-1, -2);
        p.topMargin = dp(4);
        page.addView(hint, p);
    }

    private LinearLayout card() {
        LinearLayout c = vertical();
        c.setPadding(dp(15), dp(14), dp(15), dp(14));
        c.setBackground(shape(surfaceColor(), borderColor(), 18));
        return c;
    }

    private void addCard(View view, int topMargin) {
        LinearLayout.LayoutParams p = lp(-1, -2);
        p.topMargin = dp(topMargin);
        page.addView(view, p);
    }

    private Button actionButton(String title, boolean primary, boolean danger) {
        Button b = new Button(this);
        b.setText(title);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setMinHeight(dp(42));
        b.setPadding(dp(12), 0, dp(12), 0);
        int bg = primary ? primaryColor() : surfaceAltColor();
        int fg = primary ? 0xFF062B22 : (danger ? dangerColor() : textColor());
        b.setTextColor(fg);
        b.setBackground(shape(bg, primary ? 0 : borderColor(), 12));
        return b;
    }

    private EditText input(String hint, boolean decimal) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setTextColor(textColor());
        e.setHintTextColor(mutedColor());
        e.setPadding(dp(12), dp(9), dp(12), dp(9));
        e.setBackground(shape(surfaceAltColor(), borderColor(), 12));
        e.setHint(hint);
        e.setInputType(decimal
                ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return e;
    }

    private void fieldLabel(LinearLayout parent, String title, EditText e) {
        parent.addView(label(title, 11, mutedColor(), true));
        LinearLayout.LayoutParams p = lp(-1, 48);
        p.topMargin = dp(5);
        parent.addView(e, p);
    }

    private void addGap(LinearLayout parent, int height) {
        parent.addView(new View(this), lp(1, height));
    }

    private String money(double value) { return moneyFormat.format(value); }
    private String quantity(double value) { return numberFormat.format(value); }
    private String dateTime(long millis) {
        if (millis <= 0) return "—";
        return new SimpleDateFormat("dd MMM yyyy · HH:mm", new Locale("es", "ES")).format(new Date(millis));
    }
    private double decimal(String value) {
        if (value == null || value.trim().isEmpty()) return 0d;
        try { return Double.parseDouble(value.trim().replace(',', '.')); }
        catch (Exception e) { return Double.NaN; }
    }
    private int integer(String value) {
        if (value == null || value.trim().isEmpty()) return 0;
        try { return Math.max(0, (int) Math.floor(Double.parseDouble(value.trim().replace(',', '.')))); }
        catch (Exception e) { return 0; }
    }
    private TextWatcher watcher(TextAction action) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { action.accept(s.toString()); }
            @Override public void afterTextChanged(Editable s) { }
        };
    }

    private void renderHome() {
        AppDatabase.Shift shift = database.getCurrentShift();
        heading("Resumen", "El estado de tu negocio, de un vistazo.");

        LinearLayout shiftCard = card();
        shiftCard.setBackground(shape(darkMode ? 0xFF16493D : 0xFF0F6B5A, 0, 20));
        shiftCard.addView(label("TURNO ACTIVO", 10, 0xFFBFEBDD, true));
        LinearLayout row = horizontal();
        LinearLayout left = vertical();
        left.addView(label("Turno #" + shift.number, 22, 0xFFFFFFFF, true));
        TextView started = label("Iniciado " + dateTime(shift.startedAt), 11, 0xFFD6EEE6, false);
        LinearLayout.LayoutParams startedLp = lp(-1, -2);
        startedLp.topMargin = dp(4);
        left.addView(started, startedLp);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        TextView live = label("● EN CURSO", 10, 0xFFBDEBD9, true);
        live.setGravity(Gravity.CENTER);
        live.setPadding(dp(9), dp(8), dp(9), dp(8));
        live.setBackground(shape(0x33FFFFFF, 0, 20));
        row.addView(live);
        LinearLayout.LayoutParams rowLp = lp(-1, -2);
        rowLp.topMargin = dp(9);
        shiftCard.addView(row, rowLp);
        addCard(shiftCard, 15);

        double cash = database.getCashTotal(shift.id);
        double transfers = transferNet(shift.id, shift.transferTotal);
        LinearLayout stats = horizontal();
        addStat(stats, "Efectivo", money(cash));
        addStat(stats, "Transfer.", money(transfers));
        addStat(stats, "Total caja", money(cash + transfers));
        addCard(stats, 10);

        LinearLayout quick = vertical();
        quick.addView(label("Accesos rápidos", 16, textColor(), true));
        LinearLayout quickRow = horizontal();
        Button sell = actionButton("＋ Nueva venta", true, false);
        sell.setOnClickListener(v -> { currentTab = SALES; render(); });
        Button buy = actionButton("＋ Nueva compra", false, false);
        buy.setOnClickListener(v -> { currentTab = PURCHASES; render(); });
        quickRow.addView(sell, new LinearLayout.LayoutParams(0, dp(47), 1));
        LinearLayout.LayoutParams buyLp = new LinearLayout.LayoutParams(0, dp(47), 1);
        buyLp.leftMargin = dp(8);
        quickRow.addView(buy, buyLp);
        LinearLayout.LayoutParams qrLp = lp(-1, -2);
        qrLp.topMargin = dp(10);
        quick.addView(quickRow, qrLp);
        LinearLayout quickRow2 = horizontal();
        Button stock = actionButton("Ver inventario", false, false);
        stock.setOnClickListener(v -> { currentTab = INVENTORY; render(); });
        Button count = actionButton("Contar efectivo", false, false);
        count.setOnClickListener(v -> { currentTab = CASH; render(); });
        quickRow2.addView(stock, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(0, dp(44), 1);
        countLp.leftMargin = dp(8);
        quickRow2.addView(count, countLp);
        LinearLayout.LayoutParams qr2Lp = lp(-1, -2);
        qr2Lp.topMargin = dp(7);
        quick.addView(quickRow2, qr2Lp);
        addCard(quick, 18);

        LinearLayout summary = card();
        summary.addView(label("Inventario", 16, textColor(), true));
        LinearLayout metrics = horizontal();
        addMetric(metrics, String.valueOf(database.getProductCount()), "Productos");
        addMetric(metrics, String.valueOf(database.getLowStockCount()), "Stock bajo");
        addMetric(metrics, String.valueOf(database.getUncountedCount(shift.id)), "Pendientes de contar");
        LinearLayout.LayoutParams metLp = lp(-1, -2);
        metLp.topMargin = dp(12);
        summary.addView(metrics, metLp);
        addCard(summary, 12);

        LinearLayout business = card();
        business.addView(label("Actividad comercial del turno", 16, textColor(), true));
        LinearLayout businessMetrics = horizontal();
        addMetric(businessMetrics, money(database.getShiftSalesTotal(shift.id)), "Ventas");
        addMetric(businessMetrics, money(database.getShiftPurchaseTotal(shift.id)), "Compras");
        addMetric(businessMetrics, money(database.getPendingPurchaseTotal()), "Pendiente");
        LinearLayout.LayoutParams businessLp = lp(-1, -2);
        businessLp.topMargin = dp(10);
        business.addView(businessMetrics, businessLp);
        addCard(business, 12);

        LinearLayout close = card();
        close.addView(label("Cierre de turno", 16, textColor(), true));
        close.addView(label("Guarda el efectivo, las transferencias y el resultado del conteo físico. El historial no se mezcla con el turno siguiente.", 12, mutedColor(), false));
        Button closeButton = actionButton("Finalizar turno", true, false);
        closeButton.setOnClickListener(v -> confirmCloseShift());
        LinearLayout.LayoutParams closeLp = lp(-1, 48);
        closeLp.topMargin = dp(12);
        close.addView(closeButton, closeLp);
        addCard(close, 12);

        List<AppDatabase.Movement> recent = database.getRecentMovements(4);
        if (!recent.isEmpty()) {
            LinearLayout activity = card();
            activity.addView(label("Actividad reciente", 16, textColor(), true));
            for (AppDatabase.Movement m : recent) {
                LinearLayout line = horizontal();
                line.setPadding(0, dp(9), 0, dp(9));
                TextView desc = label(m.type + " · " + m.productName, 12, textColor(), true);
                line.addView(desc, new LinearLayout.LayoutParams(0, -2, 1));
                line.addView(label(quantity(m.quantity), 12, accentTextColor(), true));
                activity.addView(line);
                View divider = new View(this);
                divider.setBackgroundColor(borderColor());
                activity.addView(divider, lp(-1, 1));
            }
            addCard(activity, 12);
        }
    }

    private void addStat(LinearLayout parent, String title, String value) {
        LinearLayout c = vertical();
        c.setPadding(dp(10), dp(12), dp(8), dp(12));
        c.setBackground(shape(surfaceColor(), borderColor(), 14));
        c.addView(label(title.toUpperCase(Locale.ROOT), 9, mutedColor(), true));
        TextView amount = label(value, 15, primaryColor(), true);
        LinearLayout.LayoutParams amountLp = lp(-1, -2);
        amountLp.topMargin = dp(7);
        c.addView(amount, amountLp);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.leftMargin = dp(3);
        p.rightMargin = dp(3);
        parent.addView(c, p);
    }

    private void addMetric(LinearLayout parent, String value, String caption) {
        LinearLayout c = vertical();
        c.setGravity(Gravity.CENTER);
        c.addView(label(value, 21, primaryColor(), true));
        TextView t = label(caption, 10, mutedColor(), false);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        parent.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void confirmCloseShift() {
        AppDatabase.Shift shift = database.getCurrentShift();
        int pending = database.getUncountedCount(shift.id);
        double cash = database.getCashTotal(shift.id);
        double transfer = transferNet(shift.id, shift.transferTotal);
        String message = "Turno #" + shift.number + "\n\n" +
                "Efectivo contado: " + money(cash) + "\n" +
                "Saldo neto por transferencia: " + money(transfer) + "\n" +
                "Total de caja contado: " + money(cash + transfer) + "\n\n" +
                "Ventas registradas: " + money(database.getShiftSalesTotal(shift.id)) + "\n" +
                "Compras registradas: " + money(database.getShiftPurchaseTotal(shift.id)) + "\n" +
                "Pagos a proveedores: " + money(database.getShiftPurchasePaid(shift.id)) + "\n" +
                "Gastos operativos: " + money(database.getShiftExpenseTotal(shift.id)) + "\n" +
                "Salidas totales registradas: " + money(database.getShiftPurchasePaid(shift.id) +
                        database.getShiftExpenseTotal(shift.id)) + "\n\n" +
                "Productos sin conteo físico: " + pending + "\n\n" +
                (pending > 0
                        ? "Los productos sin conteo se guardarán con su stock registrado y no se estimarán como vendidos. Puedes volver atrás y contarlos."
                        : "Se han contado todos los productos activos.") +
                "\n\nAl cerrar, se guardará el informe y comenzará un turno nuevo.";
        new AlertDialog.Builder(this)
                .setTitle("Revisar cierre")
                .setMessage(message)
                .setNegativeButton("Volver", null)
                .setPositiveButton("Cerrar turno", (d, w) -> {
                    long closed = database.closeCurrentShift();
                    AppDatabase.Shift saved = database.getShift(closed);
                    AppDatabase.Shift next = database.getCurrentShift();
                    new AlertDialog.Builder(this)
                            .setTitle("Turno guardado")
                            .setMessage("El turno #" + (saved == null ? "—" : saved.number) +
                                    " se guardó en el historial.\n\nAhora está abierto el turno #" + next.number + ".")
                            .setPositiveButton("Continuar", (dialog, which) -> { currentTab = HOME; render(); })
                            .setNeutralButton("Ver cierre", (dialog, which) -> showShiftDetails(closed))
                            .show();
                }).show();
    }

    private void renderInventory() {
        heading("Inventario", "Catálogo, existencias y movimientos del turno actual.");
        AppDatabase.Shift shift = database.getCurrentShift();
        LinearLayout tools = horizontal();
        EditText search = input("Buscar producto, categoría o código", false);
        tools.addView(search, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button add = actionButton("＋ Añadir", true, false);
        LinearLayout.LayoutParams addLp = lp(-2, 48);
        addLp.leftMargin = dp(8);
        tools.addView(add, addLp);
        add.setOnClickListener(v -> showProductDialog(null));
        LinearLayout.LayoutParams toolsLp = lp(-1, -2);
        toolsLp.topMargin = dp(13);
        page.addView(tools, toolsLp);

        LinearLayout filterStats = horizontal();
        filterStats.addView(label(database.getProductCount() + " productos", 11, mutedColor(), true));
        TextView low = label(database.getLowStockCount() + " con stock bajo", 11, dangerColor(), true);
        low.setGravity(Gravity.RIGHT);
        filterStats.addView(low, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams fsLp = lp(-1, -2);
        fsLp.topMargin = dp(12);
        page.addView(filterStats, fsLp);

        LinearLayout list = vertical();
        LinearLayout.LayoutParams listLp = lp(-1, -2);
        listLp.topMargin = dp(5);
        page.addView(list, listLp);
        renderProductList(list, "");
        search.addTextChangedListener(watcher(q -> renderProductList(list, q)));
    }

    private void renderProductList(LinearLayout list, String query) {
        list.removeAllViews();
        List<AppDatabase.Product> products = database.getProducts(query);
        if (products.isEmpty()) {
            LinearLayout empty = card();
            empty.setGravity(Gravity.CENTER);
            TextView art = label("▤", 36, primaryColor(), true);
            art.setGravity(Gravity.CENTER);
            empty.addView(art);
            TextView title = label(query == null || query.trim().isEmpty()
                    ? "Tu inventario comienza aquí" : "No se encontraron productos", 16, textColor(), true);
            title.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams titleLp = lp(-1, -2);
            titleLp.topMargin = dp(8);
            empty.addView(title, titleLp);
            TextView detail = label(query == null || query.trim().isEmpty()
                    ? "Todavía no hay productos. Añade los tuyos para empezar. No cargamos artículos de ejemplo."
                    : "Prueba con otro nombre, categoría o código.", 12, mutedColor(), false);
            detail.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams detailLp = lp(-1, -2);
            detailLp.topMargin = dp(5);
            empty.addView(detail, detailLp);
            Button create = actionButton("Añadir primer producto", true, false);
            create.setOnClickListener(v -> showProductDialog(null));
            LinearLayout.LayoutParams createLp = lp(-1, 46);
            createLp.topMargin = dp(14);
            empty.addView(create, createLp);
            LinearLayout.LayoutParams p = lp(-1, -2);
            p.topMargin = dp(12);
            list.addView(empty, p);
            return;
        }

        for (AppDatabase.Product product : products) {
            LinearLayout item = card();
            LinearLayout top = horizontal();
            LinearLayout titleGroup = vertical();
            titleGroup.addView(label(product.name, 15, textColor(), true));
            String detail = (product.category.isEmpty() ? "Sin categoría" : product.category) +
                    "  ·  " + (product.barcode.isEmpty() ? product.unit : product.barcode);
            TextView meta = label(detail, 10, mutedColor(), false);
            LinearLayout.LayoutParams metaLp = lp(-1, -2);
            metaLp.topMargin = dp(3);
            titleGroup.addView(meta, metaLp);
            top.addView(titleGroup, new LinearLayout.LayoutParams(0, -2, 1));
            Button edit = actionButton("Editar", false, false);
            top.addView(edit, lp(-2, 38));
            edit.setOnClickListener(v -> showProductDialog(database.getProduct(product.id)));
            item.addView(top);

            LinearLayout values = horizontal();
            values.setPadding(dp(10), dp(9), dp(10), dp(9));
            values.setBackground(shape(surfaceAltColor(), 0, 12));
            LinearLayout stockBox = vertical();
            stockBox.addView(label("STOCK ACTUAL", 9, mutedColor(), true));
            stockBox.addView(label(quantity(product.stock) + " " + product.unit, 17,
                    product.minStock > 0 && product.stock <= product.minStock ? dangerColor() : primaryColor(), true));
            values.addView(stockBox, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout priceBox = vertical();
            priceBox.setGravity(Gravity.CENTER);
            priceBox.addView(label("VENTA", 9, mutedColor(), true));
            priceBox.addView(label(money(product.price), 14, textColor(), true));
            values.addView(priceBox, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout costBox = vertical();
            costBox.setGravity(Gravity.RIGHT);
            costBox.addView(label("COMPRA", 9, mutedColor(), true));
            costBox.addView(label(money(product.costPrice), 14, textColor(), true));
            values.addView(costBox, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams valuesLp = lp(-1, -2);
            valuesLp.topMargin = dp(11);
            item.addView(values, valuesLp);

            LinearLayout actions = horizontal();
            Button entry = actionButton("+ Entrada", false, false);
            Button waste = actionButton("− Merma", false, true);
            Button count = actionButton("Contar", true, false);
            actions.addView(entry, new LinearLayout.LayoutParams(0, dp(40), 1));
            LinearLayout.LayoutParams w = new LinearLayout.LayoutParams(0, dp(40), 1);
            w.leftMargin = dp(6);
            actions.addView(waste, w);
            LinearLayout.LayoutParams c = new LinearLayout.LayoutParams(0, dp(40), 1);
            c.leftMargin = dp(6);
            actions.addView(count, c);
            LinearLayout.LayoutParams actionLp = lp(-1, -2);
            actionLp.topMargin = dp(10);
            item.addView(actions, actionLp);
            entry.setOnClickListener(v -> showMovementDialog(product, "ENTRADA"));
            waste.setOnClickListener(v -> showMovementDialog(product, "MERMA"));
            count.setOnClickListener(v -> showCountDialog(product));
            LinearLayout.LayoutParams itemLp = lp(-1, -2);
            itemLp.topMargin = dp(10);
            list.addView(item, itemLp);
        }
    }

    private void showProductDialog(AppDatabase.Product original) {
        boolean editing = original != null;
        LinearLayout form = vertical();
        form.setPadding(dp(4), dp(8), dp(4), dp(4));
        EditText name = input("Ej. Arroz", false);
        EditText category = input("Ej. Abarrotes", false);
        EditText unit = input("ud, kg, caja, litro…", false);
        EditText barcode = input("Código de barras (opcional)", false);
        EditText price = input("0", true);
        EditText costPrice = input("0", true);
        EditText minimum = input("0", true);
        EditText initial = input("0", true);

        if (editing) {
            name.setText(original.name);
            category.setText(original.category);
            unit.setText(original.unit);
            barcode.setText(original.barcode);
            price.setText(decimalString(original.price));
            costPrice.setText(decimalString(original.costPrice));
            minimum.setText(decimalString(original.minStock));
        } else {
            unit.setText("ud");
            price.setText("0");
            costPrice.setText("0");
            minimum.setText("0");
            initial.setText("0");
        }

        fieldLabel(form, "Nombre del producto *", name);
        addGap(form, 9);
        fieldLabel(form, "Categoría", category);
        addGap(form, 9);
        fieldLabel(form, "Unidad", unit);
        addGap(form, 9);
        fieldLabel(form, "Código / referencia (opcional)", barcode);
        addGap(form, 9);
        fieldLabel(form, "Precio de venta", price);
        addGap(form, 9);
        fieldLabel(form, "Coste de compra (referencia)", costPrice);
        addGap(form, 9);
        fieldLabel(form, "Aviso de stock bajo", minimum);
        if (!editing) {
            addGap(form, 9);
            fieldLabel(form, "Existencia inicial", initial);
        }

        ScrollView scroller = new ScrollView(this);
        scroller.setFillViewport(false);
        scroller.addView(form, new ScrollView.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(editing ? "Editar producto" : "Nuevo producto")
                .setView(scroller)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(editing ? "Guardar cambios" : "Crear producto", null)
                .setNeutralButton(editing ? "Archivar" : null, null)
                .create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String productName = name.getText().toString().trim();
                double p = decimal(price.getText().toString());
                double cp = decimal(costPrice.getText().toString());
                double min = decimal(minimum.getText().toString());
                double start = editing ? 0d : decimal(initial.getText().toString());
                if (productName.isEmpty()) {
                    name.setError("Escribe un nombre");
                    return;
                }
                if (Double.isNaN(p) || Double.isNaN(cp) || Double.isNaN(min) || Double.isNaN(start) ||
                        p < 0 || cp < 0 || min < 0 || start < 0) {
                    Toast.makeText(this, "Revisa los campos numéricos.", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (editing) {
                    original.name = productName;
                    original.category = category.getText().toString().trim();
                    original.unit = unit.getText().toString().trim();
                    original.barcode = barcode.getText().toString().trim();
                    original.price = p;
                    original.costPrice = cp;
                    original.minStock = min;
                    database.updateProduct(original);
                } else {
                    database.addProduct(productName, category.getText().toString(), unit.getText().toString(),
                            barcode.getText().toString(), p, cp, min, start);
                }
                dialog.dismiss();
                render();
            });
            if (editing) {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                        new AlertDialog.Builder(this)
                                .setTitle("Archivar producto")
                                .setMessage("«" + original.name + "» dejará de aparecer en el inventario activo. Los cierres anteriores se conservarán.")
                                .setNegativeButton("Cancelar", null)
                                .setPositiveButton("Archivar", (dd, ww) -> {
                                    database.archiveProduct(original.id);
                                    dialog.dismiss();
                                    render();
                                }).show());
            }
        });
        dialog.show();
    }

    private String decimalString(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.0000001d) return String.valueOf(Math.round(v));
        return String.valueOf(v);
    }

    private void showMovementDialog(AppDatabase.Product product, String type) {
        boolean entry = "ENTRADA".equals(type);
        LinearLayout form = vertical();
        form.setPadding(dp(3), dp(5), dp(3), 0);
        form.addView(label(product.name, 14, textColor(), true));
        addGap(form, 8);
        EditText qty = input("Cantidad", true);
        EditText note = input("Motivo o nota (opcional)", false);
        fieldLabel(form, entry ? "Cantidad que entra" : "Cantidad de merma", qty);
        addGap(form, 9);
        fieldLabel(form, "Nota", note);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(entry ? "Registrar entrada" : "Registrar merma")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar movimiento", null)
                .create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            double amount = decimal(qty.getText().toString());
            if (!(amount > 0) || Double.isInfinite(amount) || Double.isNaN(amount)) {
                qty.setError("Introduce una cantidad mayor que cero.");
                return;
            }
            String result = database.recordMovement(product.id, type, amount, note.getText().toString());
            if (!result.isEmpty()) {
                Toast.makeText(this, result, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Movimiento guardado.", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                render();
            }
        }));
        dialog.show();
    }

    private void showCountDialog(AppDatabase.Product product) {
        LinearLayout form = vertical();
        form.setPadding(dp(3), dp(5), dp(3), 0);
        form.addView(label("Stock registrado: " + quantity(product.stock) + " " + product.unit, 12, mutedColor(), false));
        addGap(form, 8);
        EditText count = input("Cantidad contada", true);
        count.setText(decimalString(product.stock));
        fieldLabel(form, "Existencia física real", count);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Conteo físico")
                .setMessage("Escribe lo que tienes realmente. El cierre calculará las unidades vendidas a partir de esta cifra.")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar conteo", null)
                .create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            double value = decimal(count.getText().toString());
            if (Double.isNaN(value) || value < 0 || Double.isInfinite(value)) {
                count.setError("Introduce una existencia válida.");
                return;
            }
            String result = database.setPhysicalCount(product.id, value);
            if (!result.isEmpty()) {
                Toast.makeText(this, result, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Conteo guardado.", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                render();
            }
        }));
        dialog.show();
    }

    private double transferNet(long shiftId, double otherTransfers) {
        return otherTransfers
                + database.getShiftTransferSales(shiftId)
                - database.getShiftTransferPurchasePaid(shiftId)
                - database.getShiftTransferExpenses(shiftId);
    }

    private double saleCartTotal() {
        double total = 0d;
        for (AppDatabase.SaleLineInput item : saleCart) total += item.quantity * item.unitPrice;
        return total;
    }

    private double purchaseCartTotal() {
        double total = 0d;
        for (AppDatabase.PurchaseLineInput item : purchaseCart) total += item.quantity * item.unitCost;
        return total;
    }

    private void renderSales() {
        AppDatabase.Shift shift = database.getCurrentShift();
        heading("Ventas", "Registra cada cobro y descuenta el stock al confirmar.");

        LinearLayout summary = card();
        summary.addView(label("VENTAS REGISTRADAS EN ESTE TURNO", 9, mutedColor(), true));
        summary.addView(label(money(database.getShiftSalesTotal(shift.id)), 24, primaryColor(), true));
        LinearLayout paySummary = horizontal();
        paySummary.addView(label("Efectivo " + money(database.getShiftCashSales(shift.id)), 11, mutedColor(), false),
                new LinearLayout.LayoutParams(0, -2, 1));
        paySummary.addView(label("Transferencia " + money(database.getShiftTransferSales(shift.id)), 11, mutedColor(), false),
                new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams payLp = lp(-1, -2);
        payLp.topMargin = dp(6);
        summary.addView(paySummary, payLp);
        addCard(summary, 12);

        LinearLayout cart = card();
        cart.addView(label("Venta actual", 16, textColor(), true));
        if (saleCart.isEmpty()) {
            TextView empty = label("Todavía no has añadido productos.", 12, mutedColor(), false);
            LinearLayout.LayoutParams emptyLp = lp(-1, -2);
            emptyLp.topMargin = dp(7);
            cart.addView(empty, emptyLp);
        } else {
            for (int i = 0; i < saleCart.size(); i++) {
                final int index = i;
                AppDatabase.SaleLineInput line = saleCart.get(i);
                AppDatabase.Product product = database.getProduct(line.productId);
                String productName = product == null ? "Producto no disponible" : product.name;
                LinearLayout row = horizontal();
                LinearLayout info = vertical();
                info.addView(label(productName, 13, textColor(), true));
                info.addView(label(quantity(line.quantity) + " × " + money(line.unitPrice) +
                        " = " + money(line.quantity * line.unitPrice), 11, mutedColor(), false));
                row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
                Button remove = actionButton("Quitar", false, true);
                row.addView(remove, lp(-2, 36));
                remove.setOnClickListener(v -> { saleCart.remove(index); render(); });
                LinearLayout.LayoutParams rowLp = lp(-1, -2);
                rowLp.topMargin = dp(8);
                cart.addView(row, rowLp);
                View divider = new View(this);
                divider.setBackgroundColor(borderColor());
                cart.addView(divider, lp(-1, 1));
            }
        }
        LinearLayout totalRow = horizontal();
        totalRow.addView(label("TOTAL A COBRAR", 11, mutedColor(), true), new LinearLayout.LayoutParams(0, -2, 1));
        totalRow.addView(label(money(saleCartTotal()), 20, primaryColor(), true));
        LinearLayout.LayoutParams totalLp = lp(-1, -2);
        totalLp.topMargin = dp(12);
        cart.addView(totalRow, totalLp);
        addCard(cart, 10);

        LinearLayout tools = horizontal();
        EditText search = input("Buscar producto para vender", false);
        tools.addView(search, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams toolsLp = lp(-1, -2);
        toolsLp.topMargin = dp(14);
        page.addView(tools, toolsLp);
        LinearLayout catalog = vertical();
        LinearLayout.LayoutParams catLp = lp(-1, -2);
        catLp.topMargin = dp(6);
        page.addView(catalog, catLp);
        renderSaleCatalog(catalog, "");
        search.addTextChangedListener(watcher(q -> renderSaleCatalog(catalog, q)));

        LinearLayout checkout = card();
        checkout.addView(label("Cobro", 16, textColor(), true));
        EditText customer = input("Nombre del cliente (opcional)", false);
        addGap(checkout, 7);
        fieldLabel(checkout, "Cliente", customer);
        addGap(checkout, 10);
        checkout.addView(label("¿Cómo te pagaron?", 11, mutedColor(), true));
        RadioGroup paymentMethods = new RadioGroup(this);
        paymentMethods.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton cashMethod = new RadioButton(this);
        cashMethod.setId(View.generateViewId());
        cashMethod.setText("Efectivo");
        cashMethod.setTextColor(textColor());
        RadioButton transferMethod = new RadioButton(this);
        transferMethod.setId(View.generateViewId());
        transferMethod.setText("Transferencia");
        transferMethod.setTextColor(textColor());
        paymentMethods.addView(cashMethod);
        paymentMethods.addView(transferMethod);
        checkout.addView(paymentMethods);
        TextView paymentHint = label("Se registrará automáticamente el total de " +
                money(saleCartTotal()) + " en el método que selecciones. No tienes que escribir importes.", 10, mutedColor(), false);
        LinearLayout.LayoutParams hintLp = lp(-1, -2);
        hintLp.topMargin = dp(5);
        checkout.addView(paymentHint, hintLp);
        Button confirm = actionButton("Confirmar y cobrar venta", true, false);
        LinearLayout.LayoutParams confirmLp = lp(-1, 48);
        confirmLp.topMargin = dp(12);
        checkout.addView(confirm, confirmLp);
        confirm.setOnClickListener(v -> {
            if (saleCart.isEmpty()) {
                Toast.makeText(this, "Añade al menos un producto.", Toast.LENGTH_SHORT).show();
                return;
            }
            int selectedMethod = paymentMethods.getCheckedRadioButtonId();
            if (selectedMethod == -1) {
                Toast.makeText(this, "Selecciona si te pagaron en efectivo o por transferencia.", Toast.LENGTH_SHORT).show();
                return;
            }
            double saleTotal = saleCartTotal();
            double cashValue = selectedMethod == cashMethod.getId() ? saleTotal : 0d;
            double transferValue = selectedMethod == transferMethod.getId() ? saleTotal : 0d;
            String error = database.recordSale(new ArrayList<>(saleCart), customer.getText().toString(),
                    cashValue, transferValue, "");
            if (!error.isEmpty()) {
                new AlertDialog.Builder(this).setTitle("No se pudo completar la venta")
                        .setMessage(error).setPositiveButton("Entendido", null).show();
                return;
            }
            double paid = saleCartTotal();
            saleCart.clear();
            Toast.makeText(this, "Venta registrada. El inventario se ha actualizado.", Toast.LENGTH_LONG).show();
            render();
            new AlertDialog.Builder(this).setTitle("Venta completada")
                    .setMessage("Total cobrado: " + money(paid) + "\nEl stock se ha descontado automáticamente.")
                    .setPositiveButton("Aceptar", null).show();
        });
        addCard(checkout, 12);

        List<AppDatabase.TransactionSummary> recent = database.getRecentSales(shift.id, 8);
        if (!recent.isEmpty()) {
            LinearLayout history = card();
            history.addView(label("Ventas recientes", 16, textColor(), true));
            for (AppDatabase.TransactionSummary sale : recent) {
                LinearLayout row = horizontal();
                LinearLayout info = vertical();
                info.addView(label("Venta #" + sale.id +
                        (sale.party.isEmpty() ? "" : " · " + sale.party), 12, textColor(), true));
                info.addView(label(dateTime(sale.createdAt) + " · Efectivo " + money(sale.cash) +
                        " · Transfer. " + money(sale.transfer), 10, mutedColor(), false));
                row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(label(money(sale.total), 14, primaryColor(), true));
                LinearLayout.LayoutParams rowLp = lp(-1, -2);
                rowLp.topMargin = dp(9);
                history.addView(row, rowLp);
                View divider = new View(this);
                divider.setBackgroundColor(borderColor());
                history.addView(divider, lp(-1, 1));
            }
            addCard(history, 12);
        }
    }

    private void renderSaleCatalog(LinearLayout list, String query) {
        list.removeAllViews();
        List<AppDatabase.Product> products = database.getProducts(query);
        if (products.isEmpty()) {
            list.addView(label(query == null || query.trim().isEmpty()
                    ? "Añade productos en Stock para empezar a vender."
                    : "No se encontraron productos.", 11, mutedColor(), false));
            return;
        }
        for (AppDatabase.Product product : products) {
            LinearLayout row = card();
            LinearLayout info = vertical();
            info.addView(label(product.name, 13, textColor(), true));
            info.addView(label("Disponible: " + quantity(product.stock) + " " + product.unit +
                    " · Precio: " + money(product.price), 10, mutedColor(), false));
            LinearLayout top = horizontal();
            top.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            Button add = actionButton(product.stock > 0 ? "Añadir" : "Agotado", true, false);
            add.setEnabled(product.stock > 0);
            top.addView(add, lp(-2, 38));
            row.addView(top);
            add.setOnClickListener(v -> showAddSaleItemDialog(product));
            LinearLayout.LayoutParams itemLp = lp(-1, -2);
            itemLp.topMargin = dp(6);
            list.addView(row, itemLp);
        }
    }

    private void showAddSaleItemDialog(AppDatabase.Product product) {
        LinearLayout form = vertical();
        form.setPadding(dp(4), dp(5), dp(4), 0);
        form.addView(label("Disponible: " + quantity(product.stock) + " " + product.unit, 11, mutedColor(), false));
        addGap(form, 8);
        EditText qty = input("Cantidad", true);
        EditText price = input("Precio unitario", true);
        qty.setText("1");
        price.setText(decimalString(product.price));
        fieldLabel(form, "Cantidad", qty);
        addGap(form, 8);
        fieldLabel(form, "Precio de venta por unidad", price);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Añadir a la venta")
                .setView(form).setNegativeButton("Cancelar", null).setPositiveButton("Añadir", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            double amount = decimal(qty.getText().toString());
            double unitPrice = decimal(price.getText().toString());
            if (!(amount > 0) || Double.isNaN(amount) || Double.isInfinite(amount) ||
                    unitPrice < 0 || Double.isNaN(unitPrice) || Double.isInfinite(unitPrice)) {
                Toast.makeText(this, "Introduce una cantidad y un precio válidos.", Toast.LENGTH_SHORT).show();
                return;
            }
            double existing = 0d;
            for (AppDatabase.SaleLineInput line : saleCart) {
                if (line.productId == product.id) existing += line.quantity;
            }
            if (existing + amount > product.stock + 0.0000001d) {
                Toast.makeText(this, "No hay suficiente stock para esa cantidad.", Toast.LENGTH_LONG).show();
                return;
            }
            // Mantener las líneas separadas conserva precios distintos dentro de una misma venta.
            saleCart.add(new AppDatabase.SaleLineInput(product.id, amount, unitPrice));
            dialog.dismiss();
            render();
        }));
        dialog.show();
    }

    private void renderPurchases() {
        AppDatabase.Shift shift = database.getCurrentShift();
        heading("Compras", "Registra la mercancía recibida y el pago al proveedor.");

        LinearLayout summary = card();
        summary.addView(label("COMPRAS REGISTRADAS EN ESTE TURNO", 9, mutedColor(), true));
        summary.addView(label(money(database.getShiftPurchaseTotal(shift.id)), 24, primaryColor(), true));
        summary.addView(label("Pendiente total a proveedores: " +
                money(database.getPendingPurchaseTotal()), 11,
                database.getPendingPurchaseTotal() > 0 ? dangerColor() : mutedColor(), true));
        addCard(summary, 12);

        LinearLayout cart = card();
        cart.addView(label("Compra actual", 16, textColor(), true));
        if (purchaseCart.isEmpty()) {
            TextView empty = label("Añade los productos que has recibido.", 12, mutedColor(), false);
            LinearLayout.LayoutParams emptyLp = lp(-1, -2);
            emptyLp.topMargin = dp(7);
            cart.addView(empty, emptyLp);
        } else {
            for (int i = 0; i < purchaseCart.size(); i++) {
                final int index = i;
                AppDatabase.PurchaseLineInput line = purchaseCart.get(i);
                AppDatabase.Product product = database.getProduct(line.productId);
                String productName = product == null ? "Producto no disponible" : product.name;
                LinearLayout row = horizontal();
                LinearLayout info = vertical();
                info.addView(label(productName, 13, textColor(), true));
                info.addView(label(quantity(line.quantity) + " × " + money(line.unitCost) +
                        " = " + money(line.quantity * line.unitCost), 11, mutedColor(), false));
                row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
                Button remove = actionButton("Quitar", false, true);
                row.addView(remove, lp(-2, 36));
                remove.setOnClickListener(v -> { purchaseCart.remove(index); render(); });
                LinearLayout.LayoutParams rowLp = lp(-1, -2);
                rowLp.topMargin = dp(8);
                cart.addView(row, rowLp);
                View divider = new View(this);
                divider.setBackgroundColor(borderColor());
                cart.addView(divider, lp(-1, 1));
            }
        }
        LinearLayout totalRow = horizontal();
        totalRow.addView(label("TOTAL DE COMPRA", 11, mutedColor(), true), new LinearLayout.LayoutParams(0, -2, 1));
        totalRow.addView(label(money(purchaseCartTotal()), 20, primaryColor(), true));
        LinearLayout.LayoutParams totalLp = lp(-1, -2);
        totalLp.topMargin = dp(12);
        cart.addView(totalRow, totalLp);
        addCard(cart, 10);

        LinearLayout tools = horizontal();
        EditText search = input("Buscar producto recibido", false);
        tools.addView(search, new LinearLayout.LayoutParams(0, dp(48), 1));
        LinearLayout.LayoutParams toolsLp = lp(-1, -2);
        toolsLp.topMargin = dp(14);
        page.addView(tools, toolsLp);
        LinearLayout catalog = vertical();
        LinearLayout.LayoutParams catLp = lp(-1, -2);
        catLp.topMargin = dp(6);
        page.addView(catalog, catLp);
        renderPurchaseCatalog(catalog, "");
        search.addTextChangedListener(watcher(q -> renderPurchaseCatalog(catalog, q)));

        LinearLayout checkout = card();
        checkout.addView(label("Proveedor y forma de pago", 16, textColor(), true));
        EditText supplier = input("Nombre del proveedor (opcional)", false);
        addGap(checkout, 7);
        fieldLabel(checkout, "Proveedor", supplier);
        addGap(checkout, 10);
        checkout.addView(label("¿Cómo pagaste esta compra?", 11, mutedColor(), true));
        RadioGroup paymentMethods = new RadioGroup(this);
        paymentMethods.setOrientation(RadioGroup.VERTICAL);
        RadioButton cashMethod = new RadioButton(this);
        cashMethod.setId(View.generateViewId());
        cashMethod.setText("Efectivo · Pagar todo");
        cashMethod.setTextColor(textColor());
        RadioButton transferMethod = new RadioButton(this);
        transferMethod.setId(View.generateViewId());
        transferMethod.setText("Transferencia · Pagar todo");
        transferMethod.setTextColor(textColor());
        RadioButton pendingMethod = new RadioButton(this);
        pendingMethod.setId(View.generateViewId());
        pendingMethod.setText("Dejar pendiente");
        pendingMethod.setTextColor(textColor());
        paymentMethods.addView(cashMethod);
        paymentMethods.addView(transferMethod);
        paymentMethods.addView(pendingMethod);
        checkout.addView(paymentMethods);
        TextView paymentHint = label("Total de la compra: " + money(purchaseCartTotal()) +
                ". Elige una opción; si queda pendiente podrás abonar después.", 10, mutedColor(), false);
        LinearLayout.LayoutParams hintLp = lp(-1, -2);
        hintLp.topMargin = dp(5);
        checkout.addView(paymentHint, hintLp);
        Button confirm = actionButton("Confirmar compra y sumar al stock", true, false);
        LinearLayout.LayoutParams confirmLp = lp(-1, 48);
        confirmLp.topMargin = dp(12);
        checkout.addView(confirm, confirmLp);
        confirm.setOnClickListener(v -> {
            if (purchaseCart.isEmpty()) {
                Toast.makeText(this, "Añade al menos un producto.", Toast.LENGTH_SHORT).show();
                return;
            }
            int selectedMethod = paymentMethods.getCheckedRadioButtonId();
            if (selectedMethod == -1) {
                Toast.makeText(this, "Selecciona efectivo, transferencia o dejar pendiente.", Toast.LENGTH_SHORT).show();
                return;
            }
            double total = purchaseCartTotal();
            double cashValue = selectedMethod == cashMethod.getId() ? total : 0d;
            double transferValue = selectedMethod == transferMethod.getId() ? total : 0d;
            double balance = Math.max(0d, total - cashValue - transferValue);
            String error = database.recordPurchase(new ArrayList<>(purchaseCart), supplier.getText().toString(),
                    cashValue, transferValue, "");
            if (!error.isEmpty()) {
                new AlertDialog.Builder(this).setTitle("No se pudo guardar la compra")
                        .setMessage(error).setPositiveButton("Entendido", null).show();
                return;
            }
            purchaseCart.clear();
            render();
            new AlertDialog.Builder(this).setTitle("Compra registrada")
                    .setMessage("Se añadieron las unidades al stock.\nTotal: " + money(total) +
                            "\nPendiente de pago: " + money(balance))
                    .setPositiveButton("Aceptar", null).show();
        });
        addCard(checkout, 12);

        List<AppDatabase.TransactionSummary> recent = database.getRecentPurchases(shift.id, 8);
        if (!recent.isEmpty()) {
            LinearLayout history = card();
            history.addView(label("Compras recientes", 16, textColor(), true));
            for (AppDatabase.TransactionSummary purchase : recent) {
                LinearLayout row = horizontal();
                LinearLayout info = vertical();
                info.addView(label("Compra #" + purchase.id +
                        (purchase.party.isEmpty() ? "" : " · " + purchase.party), 12, textColor(), true));
                info.addView(label(dateTime(purchase.createdAt) + " · Pagado " +
                        money(purchase.cash + purchase.transfer), 10, mutedColor(), false));
                if (purchase.balance > 0) info.addView(label("Pendiente: " + money(purchase.balance), 10, dangerColor(), true));
                row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(label(money(purchase.total), 14, primaryColor(), true));
                LinearLayout.LayoutParams rowLp = lp(-1, -2);
                rowLp.topMargin = dp(9);
                history.addView(row, rowLp);
                View divider = new View(this);
                divider.setBackgroundColor(borderColor());
                history.addView(divider, lp(-1, 1));
            }
            addCard(history, 12);
        }
        renderPendingPurchases();
    }

    private void renderPendingPurchases() {
        List<AppDatabase.TransactionSummary> pending = database.getPendingPurchases(20);
        if (pending.isEmpty()) return;
        LinearLayout card = card();
        card.addView(label("Saldos pendientes a proveedores", 16, textColor(), true));
        card.addView(label("Registra un abono cuando pagues una deuda. Esto no modifica el stock.", 10, mutedColor(), false));
        for (AppDatabase.TransactionSummary purchase : pending) {
            LinearLayout row = horizontal();
            LinearLayout info = vertical();
            info.addView(label("Compra #" + purchase.id +
                    (purchase.party.isEmpty() ? "" : " · " + purchase.party), 12, textColor(), true));
            info.addView(label("Total " + money(purchase.total) + " · Pagado " +
                    money(purchase.cash + purchase.transfer), 10, mutedColor(), false));
            info.addView(label("Pendiente: " + money(purchase.balance), 11, dangerColor(), true));
            row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            Button pay = actionButton("Abonar", true, false);
            row.addView(pay, lp(-2, 38));
            pay.setOnClickListener(v -> showPurchasePaymentDialog(purchase));
            LinearLayout.LayoutParams rowLp = lp(-1, -2);
            rowLp.topMargin = dp(9);
            card.addView(row, rowLp);
            View divider = new View(this);
            divider.setBackgroundColor(borderColor());
            card.addView(divider, lp(-1, 1));
        }
        addCard(card, 12);
    }

    private void showPurchasePaymentDialog(AppDatabase.TransactionSummary purchase) {
        LinearLayout form = vertical();
        form.setPadding(dp(4), dp(6), dp(4), 0);
        form.addView(label("Saldo pendiente: " + money(purchase.balance), 13, dangerColor(), true));
        addGap(form, 8);
        EditText amount = input("Importe del abono", true);
        amount.setText(decimalString(purchase.balance));
        fieldLabel(form, "Cantidad que vas a abonar", amount);
        addGap(form, 10);
        form.addView(label("¿Cómo vas a pagar?", 11, mutedColor(), true));
        RadioGroup paymentMethods = new RadioGroup(this);
        paymentMethods.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton cashMethod = new RadioButton(this);
        cashMethod.setId(View.generateViewId());
        cashMethod.setText("Efectivo");
        cashMethod.setTextColor(textColor());
        RadioButton transferMethod = new RadioButton(this);
        transferMethod.setId(View.generateViewId());
        transferMethod.setText("Transferencia");
        transferMethod.setTextColor(textColor());
        paymentMethods.addView(cashMethod);
        paymentMethods.addView(transferMethod);
        form.addView(paymentMethods);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Abonar compra #" + purchase.id)
                .setView(form).setNegativeButton("Cancelar", null).setPositiveButton("Guardar abono", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            double value = decimal(amount.getText().toString());
            if (Double.isNaN(value) || Double.isInfinite(value) || value <= 0) {
                Toast.makeText(this, "Introduce un abono válido.", Toast.LENGTH_SHORT).show();
                return;
            }
            int selectedMethod = paymentMethods.getCheckedRadioButtonId();
            if (selectedMethod == -1) {
                Toast.makeText(this, "Selecciona el método de pago.", Toast.LENGTH_SHORT).show();
                return;
            }
            double c = selectedMethod == cashMethod.getId() ? value : 0d;
            double t = selectedMethod == transferMethod.getId() ? value : 0d;
            String error = database.addPurchasePayment(purchase.id, c, t, "Abono de proveedor");
            if (!error.isEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            render();
            Toast.makeText(this, "Abono registrado.", Toast.LENGTH_SHORT).show();
        }));
        dialog.show();
    }

    private void renderPurchaseCatalog(LinearLayout list, String query) {
        list.removeAllViews();
        List<AppDatabase.Product> products = database.getProducts(query);
        if (products.isEmpty()) {
            list.addView(label("Primero registra el producto en Stock para poder comprarlo.", 11, mutedColor(), false));
            return;
        }
        for (AppDatabase.Product product : products) {
            LinearLayout row = card();
            LinearLayout info = vertical();
            info.addView(label(product.name, 13, textColor(), true));
            info.addView(label("En stock: " + quantity(product.stock) + " " + product.unit +
                    " · Coste guardado: " + money(product.costPrice), 10, mutedColor(), false));
            LinearLayout top = horizontal();
            top.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            Button add = actionButton("Añadir", true, false);
            top.addView(add, lp(-2, 38));
            row.addView(top);
            add.setOnClickListener(v -> showAddPurchaseItemDialog(product));
            LinearLayout.LayoutParams itemLp = lp(-1, -2);
            itemLp.topMargin = dp(6);
            list.addView(row, itemLp);
        }
    }

    private void showAddPurchaseItemDialog(AppDatabase.Product product) {
        LinearLayout form = vertical();
        form.setPadding(dp(4), dp(5), dp(4), 0);
        form.addView(label("Las unidades se sumarán al inventario al confirmar la compra.", 11, mutedColor(), false));
        addGap(form, 8);
        EditText qty = input("Cantidad recibida", true);
        EditText cost = input("Coste por unidad", true);
        qty.setText("1");
        cost.setText(decimalString(product.costPrice));
        fieldLabel(form, "Cantidad recibida", qty);
        addGap(form, 8);
        fieldLabel(form, "Coste de compra por unidad", cost);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Añadir a la compra")
                .setView(form).setNegativeButton("Cancelar", null).setPositiveButton("Añadir", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            double amount = decimal(qty.getText().toString());
            double unitCost = decimal(cost.getText().toString());
            if (!(amount > 0) || Double.isNaN(amount) || Double.isInfinite(amount) ||
                    unitCost < 0 || Double.isNaN(unitCost) || Double.isInfinite(unitCost)) {
                Toast.makeText(this, "Introduce una cantidad y un coste válidos.", Toast.LENGTH_SHORT).show();
                return;
            }
            // Mantener líneas separadas conserva costes distintos del mismo producto en una factura.
            purchaseCart.add(new AppDatabase.PurchaseLineInput(product.id, amount, unitCost));
            dialog.dismiss();
            render();
        }));
        dialog.show();
    }

    private void renderMore() {
        heading("Más opciones", "Herramientas de caja y administración del negocio.");
        addMoreOption("Caja", "Conteo de efectivo, transferencias y salidas de dinero.", "$", CASH);
        addMoreOption("Turnos e informes", "Cierres guardados, detalles y exportación de informes.", "◷", HISTORY);
        addMoreOption("Ayuda", "Aprende a usar Ventas, Compras, Stock, Caja y Turnos.", "?", HELP);
        addMoreOption("Ajustes", "Apariencia, almacenamiento local y reinicio de datos.", "⚙", SETTINGS);
    }

    private void addMoreOption(String title, String subtitle, String icon, String target) {
        LinearLayout item = card();
        LinearLayout row = horizontal();
        TextView symbol = label(icon, 22, primaryColor(), true);
        symbol.setGravity(Gravity.CENTER);
        row.addView(symbol, lp(42, 42));
        LinearLayout info = vertical();
        info.addView(label(title, 15, textColor(), true));
        info.addView(label(subtitle, 11, mutedColor(), false));
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, -2, 1);
        infoLp.leftMargin = dp(9);
        row.addView(info, infoLp);
        item.addView(row);
        item.setOnClickListener(v -> { currentTab = target; render(); });
        addCard(item, 10);
    }

    private void renderHelp() {
        heading("Ayuda", "Guía rápida para llevar el negocio sin duplicar cobros ni movimientos.");

        LinearLayout guide = card();
        addHelpSection(guide, "1. Primeros pasos · Stock",
                "Antes de vender o comprar, registra cada artículo en Stock → Añadir. " +
                "Pon nombre, unidad, precio de venta, coste de compra, aviso de stock bajo y existencia inicial. " +
                "No se cargan productos de ejemplo.");
        addHelpSection(guide, "2. Registrar una compra",
                "Entra en Compras, busca un producto ya registrado y añádelo con la cantidad recibida y su coste por unidad. " +
                "Elige Efectivo, Transferencia o Dejar pendiente y confirma. La mercancía se suma al inventario una sola vez. " +
                "Si queda pendiente, aparece abajo en Saldos pendientes a proveedores y puedes abonarla después.");
        addHelpSection(guide, "3. Registrar una venta",
                "En Ventas, busca el producto y pulsa Añadir. Indica la cantidad y revisa el precio unitario. " +
                "En Cobro, toca Efectivo o Transferencia. La aplicación registra automáticamente el total en el método elegido; " +
                "no tienes que escribir importes ni ceros. Al confirmar, descuenta las unidades del stock. " +
                "No permite vender más unidades de las disponibles.");
        addHelpSection(guide, "4. Movimientos de inventario",
                "En Stock puedes registrar entradas adicionales, mermas y conteos físicos. " +
                "Usa Conteo para introducir lo que tienes realmente. Las ventas registradas se guardan aparte y no se deben volver " +
                "a descontar manualmente con una merma.");
        addHelpSection(guide, "5. Caja · Entradas y salidas",
                "Cuenta el efectivo real con las denominaciones. Las transferencias de las ventas se suman automáticamente; " +
                "el campo de otras transferencias sirve solo para entradas que no sean ventas registradas. " +
                "Los pagos a proveedores son salidas de dinero por mercancía; aparecen separados de los gastos operativos " +
                "(transporte, electricidad, limpieza y similares). Por eso los gastos operativos pueden marcar 0 aunque hayas " +
                "pagado una compra: el pago al proveedor aparece en su propia línea. Esta versión 1.3 se instala como aplicación " +
                "independiente de las anteriores: no borra sus datos, pero empieza con su propia base local y no importa automáticamente el catálogo anterior.");
        addHelpSection(guide, "6. Gastos y pagos a proveedores",
                "Usa Registrar gasto para salidas como transporte o electricidad. No registres la compra de mercancía como gasto " +
                "operativo: se registra desde Compras. Si una compra quedó pendiente, usa Abonar y selecciona el método de pago.");
        addHelpSection(guide, "7. Cerrar un turno",
                "Antes de cerrar, cuenta el efectivo y, si puedes, haz el conteo físico de los productos. Revisa ventas, compras, " +
                "pagos a proveedores, gastos operativos y saldos pendientes. Al cerrar, se guarda el informe y se abre el siguiente turno. " +
                "Después puedes consultar o exportar el cierre desde Más → Turnos e informes.");
        addHelpSection(guide, "8. Datos y privacidad",
                "La información se guarda localmente en el almacenamiento privado de esta aplicación. No hay sincronización en la nube. " +
                "Exporta los informes de los turnos importantes y conserva esos archivos. No uses Reiniciar datos salvo que quieras borrar " +
                "el catálogo, movimientos y cierres guardados.");
        addHelpSection(guide, "9. Tablets y teclado físico",
                "La interfaz se ajusta a la anchura disponible y permite girar la pantalla a horizontal o vertical. En tablets con teclado físico, " +
                "puedes navegar con Ctrl+1 Inicio, Ctrl+2 Ventas, Ctrl+3 Compras, Ctrl+4 Stock y Ctrl+5 Más. " +
                "Usa Tab, las flechas y Enter para moverte por los controles compatibles.");
        addCard(guide, 12);
    }

    private void addHelpSection(LinearLayout parent, String title, String body) {
        TextView heading = label(title, 14, textColor(), true);
        LinearLayout.LayoutParams headingLp = lp(-1, -2);
        headingLp.topMargin = dp(12);
        parent.addView(heading, headingLp);
        TextView detail = label(body, 12, mutedColor(), false);
        detail.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams detailLp = lp(-1, -2);
        detailLp.topMargin = dp(5);
        parent.addView(detail, detailLp);
        View divider = new View(this);
        divider.setBackgroundColor(borderColor());
        LinearLayout.LayoutParams dividerLp = lp(-1, 1);
        dividerLp.topMargin = dp(10);
        parent.addView(divider, dividerLp);
    }

    private void renderCash() {
        AppDatabase.Shift shift = database.getCurrentShift();
        heading("Caja", "Cuenta el dinero físico y contrasta los cobros del turno.");
        LinearLayout top = horizontal();
        LinearLayout shiftBox = vertical();
        shiftBox.addView(label("TURNO ACTUAL", 9, mutedColor(), true));
        shiftBox.addView(label("Turno #" + shift.number, 14, textColor(), true));
        top.addView(shiftBox, new LinearLayout.LayoutParams(0, -2, 1));
        top.addView(label(dateTime(shift.startedAt), 10, mutedColor(), false));
        LinearLayout.LayoutParams topLp = lp(-1, -2);
        topLp.topMargin = dp(12);
        page.addView(top, topLp);

        LinearLayout recorded = card();
        recorded.addView(label("COBROS REGISTRADOS EN VENTAS", 9, mutedColor(), true));
        recorded.addView(label("Total vendido: " + money(database.getShiftSalesTotal(shift.id)),
                20, primaryColor(), true));
        LinearLayout recordedRows = vertical();
        recordedRows.addView(label("Efectivo registrado: " + money(database.getShiftCashSales(shift.id)), 12, textColor(), false));
        recordedRows.addView(label("Transferencias registradas: " + money(database.getShiftTransferSales(shift.id)), 12, textColor(), false));
        recordedRows.addView(label("Compras de mercancía: " + money(database.getShiftPurchaseTotal(shift.id)), 12, textColor(), false));
        recordedRows.addView(label("Pagos a proveedores (salida): " + money(database.getShiftPurchasePaid(shift.id)), 12, dangerColor(), true));
        recordedRows.addView(label("Gastos operativos: " + money(database.getShiftExpenseTotal(shift.id)), 12, mutedColor(), false));
        recorded.addView(recordedRows);
        LinearLayout.LayoutParams recordedLp = lp(-1, -2);
        recordedLp.topMargin = dp(12);
        page.addView(recorded, recordedLp);

        LinearLayout billCard = card();
        LinearLayout header = horizontal();
        header.addView(label("Denominación", 10, mutedColor(), true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView qTitle = label("Cantidad", 10, mutedColor(), true);
        qTitle.setGravity(Gravity.CENTER);
        header.addView(qTitle, new LinearLayout.LayoutParams(0, -2, 0.85f));
        TextView sTitle = label("Subtotal", 10, mutedColor(), true);
        sTitle.setGravity(Gravity.RIGHT);
        header.addView(sTitle, new LinearLayout.LayoutParams(0, -2, 1));
        billCard.addView(header);
        LinearLayout rows = vertical();
        LinearLayout.LayoutParams rowsLp = lp(-1, -2);
        rowsLp.topMargin = dp(8);
        billCard.addView(rows, rowsLp);
        TextView cashTotal = label("Efectivo: " + money(database.getCashTotal(shift.id)), 17, primaryColor(), true);
        LinearLayout.LayoutParams cashLp = lp(-1, -2);
        cashLp.topMargin = dp(10);
        billCard.addView(cashTotal, cashLp);

        final EditText[] qtyInputs = new EditText[AppDatabase.DENOMINATIONS.length];
        final TextView[] subtotalViews = new TextView[AppDatabase.DENOMINATIONS.length];
        for (int i = 0; i < AppDatabase.DENOMINATIONS.length; i++) {
            final int index = i;
            final long denomination = AppDatabase.DENOMINATIONS[i];
            LinearLayout row = horizontal();
            row.setPadding(0, dp(5), 0, dp(5));
            TextView den = label(money(denomination), 13, textColor(), true);
            row.addView(den, new LinearLayout.LayoutParams(0, dp(42), 1));
            EditText qty = input("0", false);
            qty.setInputType(InputType.TYPE_CLASS_NUMBER);
            qty.setGravity(Gravity.CENTER);
            qty.setText(String.valueOf(database.getBillQuantity(shift.id, denomination)));
            row.addView(qty, new LinearLayout.LayoutParams(0, dp(42), 0.85f));
            TextView subtotal = label(money(0), 12, mutedColor(), true);
            subtotal.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            row.addView(subtotal, new LinearLayout.LayoutParams(0, dp(42), 1));
            rows.addView(row);
            View divider = new View(this);
            divider.setBackgroundColor(borderColor());
            rows.addView(divider, lp(-1, 1));
            qtyInputs[index] = qty;
            subtotalViews[index] = subtotal;
        }

        Runnable updateCash = () -> {
            double total = 0d;
            for (int i = 0; i < AppDatabase.DENOMINATIONS.length; i++) {
                int q = integer(qtyInputs[i].getText().toString());
                long denom = AppDatabase.DENOMINATIONS[i];
                total += q * denom;
                subtotalViews[i].setText(money(q * denom));
                database.setBillQuantity(shift.id, denom, q);
            }
            cashTotal.setText("Efectivo: " + money(total));
            updateCashGrand(shift.id);
        };
        for (EditText qty : qtyInputs) {
            qty.addTextChangedListener(watcher(q -> updateCash.run()));
        }
        addCard(billCard, 13);

        LinearLayout payments = card();
        payments.addView(label("Transferencias", 16, textColor(), true));
        addGap(payments, 6);
        payments.addView(label("Ventas recibidas: " +
                money(database.getShiftTransferSales(shift.id)), 12, textColor(), false));
        payments.addView(label("Pagos a proveedores: " +
                money(database.getShiftTransferPurchasePaid(shift.id)), 12, mutedColor(), false));
        payments.addView(label("Gastos operativos: " +
                money(database.getShiftTransferExpenses(shift.id)), 12, mutedColor(), false));
        payments.addView(label("Saldo neto por transferencia: " +
                money(transferNet(shift.id, shift.transferTotal)), 14, primaryColor(), true));
        EditText transfers = input("Otras transferencias", true);
        if (shift.transferTotal > 0d) transfers.setText(decimalString(shift.transferTotal));
        fieldLabel(payments, "Otras entradas por transferencia (opcional)", transfers);
        TextView transferHint = label("Las ventas por transferencia se suman solas y los pagos a proveedores o gastos por transferencia se descuentan. Usa el campo solo para otras entradas que no sean ventas.", 10, mutedColor(), false);
        LinearLayout.LayoutParams hintLp = lp(-1, -2);
        hintLp.topMargin = dp(5);
        payments.addView(transferHint, hintLp);
        TextView grand = label("TOTAL CAJA: " + money(database.getCashTotal(shift.id) +
                transferNet(shift.id, shift.transferTotal)), 19, primaryColor(), true);
        LinearLayout.LayoutParams grandLp = lp(-1, -2);
        grandLp.topMargin = dp(12);
        payments.addView(grand, grandLp);
        activeCashGrand = grand;
        transfers.addTextChangedListener(watcher(q -> {
            double value = decimal(q);
            if (!Double.isNaN(value) && !Double.isInfinite(value)) {
                database.setTransferTotal(shift.id, Math.max(0, value));
                grand.setText("TOTAL CAJA: " + money(database.getCashTotal(shift.id) +
                        transferNet(shift.id, Math.max(0, value))));
                updateHomeQuickTotals();
            }
        }));
        addCard(payments, 12);
        renderCashExpenses(shift.id);
        updateCashGrand(shift.id);
    }

    private void renderCashExpenses(long shiftId) {
        LinearLayout expenses = card();
        double supplierPayments = database.getShiftPurchasePaid(shiftId);
        double operatingExpenses = database.getShiftExpenseTotal(shiftId);
        expenses.addView(label("Salidas de dinero del turno", 16, textColor(), true));
        expenses.addView(label(money(supplierPayments + operatingExpenses), 22, dangerColor(), true));
        expenses.addView(label("Pagos a proveedores por mercancía: " + money(supplierPayments), 12, textColor(), false));
        expenses.addView(label("Gastos operativos adicionales: " + money(operatingExpenses), 12, mutedColor(), false));
        TextView explanation = label("Las compras de arroz y otros productos sí cuentan como salida de dinero: aparecen en Pagos a proveedores, separadas de gastos como transporte o electricidad.", 10, mutedColor(), false);
        LinearLayout.LayoutParams explanationLp = lp(-1, -2);
        explanationLp.topMargin = dp(5);
        expenses.addView(explanation, explanationLp);
        LinearLayout totals = horizontal();
        totals.addView(label("Efectivo: " + money(database.getShiftCashExpenses(shiftId)), 10, mutedColor(), false),
                new LinearLayout.LayoutParams(0, -2, 1));
        totals.addView(label("Transferencia: " + money(database.getShiftTransferExpenses(shiftId)), 10, mutedColor(), false),
                new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams totalsLp = lp(-1, -2);
        totalsLp.topMargin = dp(5);
        expenses.addView(totals, totalsLp);
        Button add = actionButton("＋ Registrar gasto", false, false);
        LinearLayout.LayoutParams addLp = lp(-1, 44);
        addLp.topMargin = dp(10);
        expenses.addView(add, addLp);
        add.setOnClickListener(v -> showExpenseDialog());
        List<AppDatabase.Movement> recent = database.getRecentExpenses(shiftId, 5);
        for (AppDatabase.Movement item : recent) {
            LinearLayout row = horizontal();
            LinearLayout info = vertical();
            info.addView(label(item.productName, 12, textColor(), true));
            info.addView(label(item.type + " · " + dateTime(item.createdAt), 10, mutedColor(), false));
            row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(label(money(item.quantity), 12, dangerColor(), true));
            LinearLayout.LayoutParams rowLp = lp(-1, -2);
            rowLp.topMargin = dp(8);
            expenses.addView(row, rowLp);
        }
        addCard(expenses, 12);
    }

    private void showExpenseDialog() {
        LinearLayout form = vertical();
        form.setPadding(dp(4), dp(6), dp(4), 0);
        EditText description = input("Ej. Transporte, electricidad, limpieza", false);
        EditText category = input("Categoría (opcional)", false);
        EditText amount = input("Importe", true);
        fieldLabel(form, "Concepto del gasto *", description);
        addGap(form, 8);
        fieldLabel(form, "Categoría", category);
        addGap(form, 8);
        fieldLabel(form, "Importe", amount);
        addGap(form, 10);
        form.addView(label("Forma de pago", 11, mutedColor(), true));
        RadioGroup methods = new RadioGroup(this);
        methods.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton cash = new RadioButton(this);
        cash.setId(View.generateViewId());
        cash.setText("Efectivo");
        cash.setTextColor(textColor());
        RadioButton transfer = new RadioButton(this);
        transfer.setId(View.generateViewId());
        transfer.setText("Transferencia");
        transfer.setTextColor(textColor());
        methods.addView(cash);
        methods.addView(transfer);
        methods.check(cash.getId());
        form.addView(methods);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Registrar gasto")
                .setView(form).setNegativeButton("Cancelar", null).setPositiveButton("Guardar gasto", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            double value = decimal(amount.getText().toString());
            if (Double.isNaN(value) || value <= 0 || Double.isInfinite(value)) {
                amount.setError("Introduce un importe mayor que cero.");
                return;
            }
            String method = methods.getCheckedRadioButtonId() == transfer.getId() ? "TRANSFERENCIA" : "EFECTIVO";
            String error = database.recordExpense(description.getText().toString(),
                    category.getText().toString(), value, method, "");
            if (!error.isEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                return;
            }
            dialog.dismiss();
            render();
            Toast.makeText(this, "Gasto guardado.", Toast.LENGTH_SHORT).show();
        }));
        dialog.show();
    }

    private void updateCashGrand(long shiftId) {
        if (activeCashGrand == null) return;
        AppDatabase.Shift shift = database.getShift(shiftId);
        double transfers = shift == null ? 0d : transferNet(shiftId, shift.transferTotal);
        activeCashGrand.setText("TOTAL CAJA: " + money(database.getCashTotal(shiftId) + transfers));
    }

    private void updateHomeQuickTotals() {
        if (CASH.equals(currentTab)) return;
    }

    private void renderHistory() {
        heading("Turnos", "Cada cierre queda guardado por separado.");
        List<AppDatabase.Shift> shifts = database.getClosedShifts();
        if (shifts.isEmpty()) {
            LinearLayout empty = card();
            empty.setGravity(Gravity.CENTER);
            empty.addView(label("◷", 34, primaryColor(), true));
            TextView title = label("Todavía no hay cierres", 16, textColor(), true);
            title.setGravity(Gravity.CENTER);
            empty.addView(title);
            TextView hint = label("Cuando finalices tu primer turno, aquí aparecerán sus totales y su informe.", 12, mutedColor(), false);
            hint.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams p = lp(-1, -2);
            p.topMargin = dp(6);
            empty.addView(hint, p);
            addCard(empty, 14);
            return;
        }
        for (AppDatabase.Shift shift : shifts) {
            LinearLayout item = card();
            LinearLayout top = horizontal();
            LinearLayout titleGroup = vertical();
            titleGroup.addView(label("Turno #" + shift.number, 16, textColor(), true));
            TextView date = label(dateTime(shift.startedAt) + "  →  " + dateTime(shift.endedAt), 10, mutedColor(), false);
            LinearLayout.LayoutParams dateLp = lp(-1, -2);
            dateLp.topMargin = dp(3);
            titleGroup.addView(date, dateLp);
            top.addView(titleGroup, new LinearLayout.LayoutParams(0, -2, 1));
            TextView total = label(money(shift.grandTotal), 16, primaryColor(), true);
            top.addView(total);
            item.addView(top);

            LinearLayout summary = horizontal();
            summary.addView(label("Efectivo " + money(shift.cashTotal), 11, mutedColor(), false),
                    new LinearLayout.LayoutParams(0, -2, 1));
            summary.addView(label("Transfer. neta " + money(shift.transferTotal), 11, mutedColor(), false),
                    new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams summaryLp = lp(-1, -2);
            summaryLp.topMargin = dp(10);
            item.addView(summary, summaryLp);
            LinearLayout commerce = vertical();
            commerce.addView(label("Ventas registradas: " + money(database.getShiftSalesTotal(shift.id)), 11, accentTextColor(), true));
            commerce.addView(label("Compras: " + money(database.getShiftPurchaseTotal(shift.id)) +
                    " · Pagado a proveedores: " + money(database.getShiftPurchasePaid(shift.id)), 10, mutedColor(), false));
            commerce.addView(label("Gastos operativos: " + money(database.getShiftExpenseTotal(shift.id)) +
                    " · Estimación por inventario: " + money(shift.inventorySales), 10, mutedColor(), false));
            commerce.addView(label("Salidas registradas: " + money(database.getShiftPurchasePaid(shift.id) +
                    database.getShiftExpenseTotal(shift.id)), 10, dangerColor(), true));
            LinearLayout.LayoutParams commerceLp = lp(-1, -2);
            commerceLp.topMargin = dp(8);
            item.addView(commerce, commerceLp);

            LinearLayout actions = horizontal();
            Button details = actionButton("Ver informe", true, false);
            Button export = actionButton("Exportar TXT", false, false);
            actions.addView(details, new LinearLayout.LayoutParams(0, dp(42), 1));
            LinearLayout.LayoutParams exportLp = new LinearLayout.LayoutParams(0, dp(42), 1);
            exportLp.leftMargin = dp(7);
            actions.addView(export, exportLp);
            LinearLayout.LayoutParams actionsLp = lp(-1, -2);
            actionsLp.topMargin = dp(10);
            item.addView(actions, actionsLp);
            details.setOnClickListener(v -> showShiftDetails(shift.id));
            export.setOnClickListener(v -> exportShift(shift.id));
            addCard(item, 10);
        }
    }

    private void showShiftDetails(long shiftId) {
        AppDatabase.Shift shift = database.getShift(shiftId);
        if (shift == null) return;
        String report = database.buildReport(shiftId);
        ScrollView scroll = new ScrollView(this);
        TextView text = label(report, 12, textColor(), false);
        text.setPadding(dp(14), dp(12), dp(14), dp(12));
        scroll.addView(text);
        new AlertDialog.Builder(this)
                .setTitle("Cierre del turno #" + shift.number)
                .setView(scroll)
                .setPositiveButton("Cerrar", null)
                .setNeutralButton("Exportar TXT", (d, w) -> exportShift(shiftId))
                .show();
    }

    private void exportShift(long shiftId) {
        AppDatabase.Shift s = database.getShift(shiftId);
        if (s == null) return;
        pendingExport = database.buildReport(shiftId);
        pendingExportName = "cierre_turno_" + s.number + ".txt";
        try {
            if (Build.VERSION.SDK_INT >= 19) {
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_TITLE, pendingExportName);
                startActivityForResult(intent, EXPORT_REQUEST);
            } else {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_SUBJECT, "Cierre de turno #" + s.number);
                share.putExtra(Intent.EXTRA_TEXT, pendingExport);
                startActivity(Intent.createChooser(share, "Guardar o compartir informe"));
            }
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir la opción de exportación.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == EXPORT_REQUEST && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("No se pudo abrir el archivo");
                out.write(pendingExport.getBytes("UTF-8"));
                Toast.makeText(this, "Informe exportado.", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Error al guardar: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private void renderSettings() {
        heading("Ajustes", "Preferencias y datos guardados en este dispositivo.");
        LinearLayout appearance = card();
        appearance.addView(label("Apariencia", 16, textColor(), true));
        CheckBox dark = new CheckBox(this);
        dark.setText("Usar tema oscuro");
        dark.setTextColor(textColor());
        dark.setButtonTintList(android.content.res.ColorStateList.valueOf(primaryColor()));
        dark.setChecked(darkMode);
        LinearLayout.LayoutParams checkLp = lp(-1, 48);
        checkLp.topMargin = dp(6);
        appearance.addView(dark, checkLp);
        dark.setOnCheckedChangeListener((button, checked) -> {
            darkMode = checked;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("dark_mode", checked).apply();
            buildShell();
            currentTab = SETTINGS;
            render();
        });
        addCard(appearance, 14);

        LinearLayout storage = card();
        storage.addView(label("Almacenamiento", 16, textColor(), true));
        storage.addView(label("Productos, movimientos, conteos y cierres se guardan en una base SQLite privada. No se crea una cuenta y no se necesita Internet.", 12, mutedColor(), false));
        addCard(storage, 10);

        LinearLayout reset = card();
        reset.addView(label("Reiniciar aplicación", 16, dangerColor(), true));
        reset.addView(label("Borra el catálogo, los conteos, los movimientos y el historial de turnos. La acción no se puede deshacer.", 12, mutedColor(), false));
        Button wipe = actionButton("Borrar todos los datos", false, true);
        LinearLayout.LayoutParams wipeLp = lp(-1, 46);
        wipeLp.topMargin = dp(11);
        reset.addView(wipe, wipeLp);
        wipe.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("¿Borrar todo?")
                .setMessage("Se eliminarán todos los productos, movimientos y cierres guardados. La aplicación comenzará vacía con un turno nuevo.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar datos", (d, w) -> {
                    database.resetAllData();
                    Toast.makeText(this, "Datos reiniciados. Inventario vacío.", Toast.LENGTH_LONG).show();
                    currentTab = HOME;
                    render();
                }).show());
        addCard(reset, 10);

        LinearLayout about = card();
        about.addView(label("Caja & Stock · 1.3.0", 14, textColor(), true));
        about.addView(label("Aplicación Android nativa · Uso sin conexión · Datos locales · Sin WebView", 11, mutedColor(), false));
        TextView credit = label("Sistema creado por Elieser", 10, mutedColor(), false);
        LinearLayout.LayoutParams creditLp = lp(-1, -2);
        creditLp.topMargin = dp(6);
        about.addView(credit, creditLp);
        addCard(about, 10);
    }
}

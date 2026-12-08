package com.geraldo.contadornativo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.OutputStream;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Aplicación 100 % nativa. No utiliza WebView ni necesita conexión a Internet.
 * Todos los datos se guardan en el almacenamiento privado de esta aplicación.
 */
public class MainActivity extends Activity {
    private static final String PREFS = "contador_nativo_datos";
    private static final String KEY_BILLS = "bills";
    private static final String KEY_INVENTORY = "inventory";
    private static final int CREATE_EXPORT = 701;
    private static final long[] DENOMINATIONS = {20000, 10000, 5000, 2000, 1000, 500, 200, 100, 50, 20, 10, 5};

    private final NumberFormat numberFormat = NumberFormat.getIntegerInstance(new Locale("es", "CO"));
    private final Map<Long, String> billData = new HashMap<>();
    private final List<Product> inventory = new ArrayList<>();

    private LinearLayout root;
    private LinearLayout content;
    private TextView footerCaption;
    private TextView footerSub;
    private TextView footerNumber;
    private String activeView = "bills";
    private String activeDay = "day1";
    private boolean showHidden = false;
    private boolean darkMode = false;
    private String exportText = "";

    private static class DayData {
        String initial = "";
        String entries = "";
        String breaks = "";
        String sold = "";
        String price = "";
        String finalOverride = "";

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("initial", initial);
                o.put("entries", entries);
                o.put("breaks", breaks);
                o.put("sold", sold);
                o.put("price", price);
                o.put("finalOverride", finalOverride);
            } catch (JSONException ignored) { }
            return o;
        }

        static DayData fromJson(JSONObject o) {
            DayData d = new DayData();
            if (o == null) return d;
            d.initial = o.optString("initial", "");
            d.entries = o.optString("entries", "");
            d.breaks = o.optString("breaks", "");
            d.sold = o.optString("sold", "");
            d.price = o.optString("price", "");
            d.finalOverride = o.optString("finalOverride", "");
            return d;
        }
    }

    private static class Product {
        String id;
        String name;
        boolean saleDay;
        boolean hidden;
        DayData d1 = new DayData();
        DayData d2 = new DayData();

        JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id);
                o.put("name", name);
                o.put("saleDay", saleDay);
                o.put("hidden", hidden);
                o.put("d1", d1.toJson());
                o.put("d2", d2.toJson());
            } catch (JSONException ignored) { }
            return o;
        }

        static Product fromJson(JSONObject o) {
            Product p = new Product();
            p.id = o.optString("id", "item_" + System.nanoTime());
            p.name = o.optString("name", "");
            p.saleDay = o.optBoolean("saleDay", false);
            Object h = o.opt("hidden");
            p.hidden = Boolean.TRUE.equals(h) || "true".equals(String.valueOf(h)) || "1".equals(String.valueOf(h));
            p.d1 = DayData.fromJson(o.optJSONObject("d1"));
            p.d2 = DayData.fromJson(o.optJSONObject("d2"));
            return p;
        }
    }

    private interface ValueChanged { void accept(String value); }

    private static class ProductViews {
        TextView available;
        TextView sold;
        TextView amount;
        EditText finalOverrideInput;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        numberFormat.setGroupingUsed(true);
        loadData();
        darkMode = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("dark_mode", true);
        buildShell();
        renderCurrent();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, int strokeColor, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(themeBackground(color));
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) d.setStroke(dp(1), themeStroke(strokeColor));
        return d;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(themeText(color));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
    }

    private void buildShell() {
        root = vertical();
        root.setBackgroundColor(themeBackground(0xFFF3F6FB));
        root.setFitsSystemWindows(true);
        root.setPadding(dp(12), dp(10), dp(12), dp(10));
        setContentView(root);

        LinearLayout tabs = horizontal();
        tabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabs.setBackground(rounded(0xFFE8EEF7, 0, 14));
        Button bills = tabButton("Contador de billetes");
        Button inv = tabButton("Inventario");
        Button settings = tabButton("Ajustes");
        bills.setOnClickListener(v -> { activeView = "bills"; renderCurrent(); });
        inv.setOnClickListener(v -> { activeView = "inventory"; renderCurrent(); });
        settings.setOnClickListener(v -> { activeView = "settings"; renderCurrent(); });
        tabs.addView(bills, new LinearLayout.LayoutParams(0, dp(46), 1));
        LinearLayout.LayoutParams invLp = new LinearLayout.LayoutParams(0, dp(46), 1);
        invLp.leftMargin = dp(5);
        tabs.addView(inv, invLp);
        LinearLayout.LayoutParams settingsLp = new LinearLayout.LayoutParams(0, dp(46), 0.8f);
        settingsLp.leftMargin = dp(5);
        tabs.addView(settings, settingsLp);
        root.addView(tabs, lp(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = vertical();
        content.setPadding(0, dp(12), 0, dp(14));
        scroll.addView(content, new android.widget.FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, 0, 1);
        scrollLp.topMargin = dp(4);
        root.addView(scroll, scrollLp);

        LinearLayout footer = horizontal();
        footer.setPadding(dp(16), dp(12), dp(16), dp(12));
        footer.setBackground(rounded(0xFF152238, 0, 16));
        if (android.os.Build.VERSION.SDK_INT >= 21) footer.setElevation(dp(5));
        LinearLayout labels = vertical();
        footerCaption = text("Total billetes", 11, 0xFF94A3B8, true);
        footerSub = text("0 billetes", 12, 0xFF94A3B8, false);
        LinearLayout.LayoutParams subLp = lp(-2, -2);
        subLp.topMargin = dp(3);
        labels.addView(footerCaption);
        labels.addView(footerSub, subLp);
        footerNumber = text("$0", 23, 0xFF7DD3FC, true);
        footerNumber.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        footer.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        footer.addView(footerNumber, lp(-2, -2));
        LinearLayout.LayoutParams footerLp = lp(-1, -2);
        footerLp.topMargin = dp(8);
        root.addView(footer, footerLp);
    }

    private Button tabButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setPadding(dp(5), 0, dp(5), 0);
        b.setTextColor(themeText(0xFF152238));
        b.setBackground(rounded(0xFFFFFFFF, 0xFFDCE4EF, 10));
        return b;
    }

    private Button button(String label, boolean primary, boolean danger) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setMinHeight(dp(42));
        b.setPadding(dp(10), 0, dp(10), 0);
        int bg = primary ? 0xFF2563EB : (danger ? 0xFFFFF7F7 : 0xFFFFFFFF);
        int fg = primary ? 0xFFFFFFFF : (danger ? 0xFFDC2626 : 0xFF152238);
        int stroke = danger ? 0xFFFECACA : 0xFFCBD5E1;
        b.setTextColor(themeText(fg));
        b.setBackground(rounded(bg, stroke, 10));
        return b;
    }

    private void renderCurrent() {
        content.removeAllViews();
        if ("bills".equals(activeView)) renderBills(); else if ("inventory".equals(activeView)) renderInventory(); else renderSettings();
    }


    private String getBillValue(long key) {
        String value = billData.get(key);
        return value == null ? "" : value;
    }

    private int themeBackground(int light) {
        if (!darkMode) return light;
        switch (light) {
            case 0xFFFFFFFF: return 0xFF202936;
            case 0xFFF3F6FB: return 0xFF111821;
            case 0xFFE8EEF7: case 0xFFEFF4FA: return 0xFF202B38;
            case 0xFFF8FAFC: case 0xFFEFF6FF: return 0xFF1A2531;
            case 0xFFFFF7F7: return 0xFF342326;
            default: return light;
        }
    }

    private int themeStroke(int light) {
        if (!darkMode) return light;
        if (light == 0) return 0;
        return 0xFF3A4858;
    }

    private int themeText(int light) {
        if (!darkMode) return light;
        switch (light) {
            case 0xFF152238: case 0xFF475569: case 0xFF64748B: return 0xFFE3EAF2;
            case 0xFF1D4ED8: return 0xFF8AB4FF;
            case 0xFF0F766E: return 0xFF6DD6C4;
            case 0xFFDC2626: return 0xFFFF8A8A;
            case 0xFF94A3B8: return 0xFFAFBBC9;
            default: return light;
        }
    }

    private void renderSettings() {
        addHeading(content, "Ajustes", "Personaliza la apariencia y el comportamiento de la aplicación.");
        LinearLayout card = vertical();
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setBackground(rounded(0xFFFFFFFF, 0xFFDCE4EF, 12));
        LinearLayout.LayoutParams cardLp = lp(-1, -2);
        cardLp.topMargin = dp(12);
        content.addView(card, cardLp);
        card.addView(text("Apariencia", 16, 0xFF152238, true));
        CheckBox dark = new CheckBox(this);
        dark.setText("Usar tema oscuro");
        dark.setTextSize(14);
        dark.setTextColor(themeText(0xFF152238));
        dark.setChecked(darkMode);
        LinearLayout.LayoutParams darkLp = lp(-1, 52);
        darkLp.topMargin = dp(6);
        card.addView(dark, darkLp);
        dark.setOnCheckedChangeListener((button, checked) -> {
            darkMode = checked;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("dark_mode", checked).apply();
            buildShell();
            renderCurrent();
        });
        TextView local = text("Almacenamiento local", 16, 0xFF152238, true);
        LinearLayout.LayoutParams localLp = lp(-1, -2);
        localLp.topMargin = dp(18);
        card.addView(local, localLp);
        card.addView(text("Los conteos, productos y ajustes se guardan en el espacio privado de esta aplicación. No necesita Internet.", 13, 0xFF64748B, false));
        TextView compat = text("Compatibilidad", 16, 0xFF152238, true);
        LinearLayout.LayoutParams compatLp = lp(-1, -2);
        compatLp.topMargin = dp(18);
        card.addView(compat, compatLp);
        card.addView(text("Versión ligera sin WebView ni bibliotecas nativas externas. La APK Java no depende de una arquitectura ARM específica.", 13, 0xFF64748B, false));
    }

    private void renderBills() {
        addHeading(content, "Contador de billetes", "Los datos se guardan automáticamente en este dispositivo.");
        Button clear = button("Limpiar conteo", false, true);
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Limpiar conteo")
                .setMessage("¿Borrar el conteo de billetes y el monto de transferencias?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Limpiar", (d, w) -> {
                    billData.clear();
                    saveBills();
                    renderCurrent();
                }).show());
        LinearLayout.LayoutParams clearLp = lp(-2, -2);
        clearLp.bottomMargin = dp(10);
        content.addView(clear, clearLp);

        LinearLayout header = horizontal();
        header.setPadding(dp(8), dp(8), dp(8), dp(8));
        header.setBackground(rounded(0xFFEFF4FA, 0, 9));
        header.addView(text("DENOMINACIÓN", 10, 0xFF64748B, true), new LinearLayout.LayoutParams(0, -2, 1.2f));
        TextView qh = text("CANTIDAD", 10, 0xFF64748B, true);
        qh.setGravity(Gravity.CENTER);
        header.addView(qh, new LinearLayout.LayoutParams(0, -2, 1));
        TextView sh = text("SUBTOTAL", 10, 0xFF64748B, true);
        sh.setGravity(Gravity.RIGHT);
        header.addView(sh, new LinearLayout.LayoutParams(0, -2, 1.1f));
        content.addView(header, lp(-1, -2));

        Map<Long, TextView> subtotals = new HashMap<>();
        Map<Long, EditText> quantities = new HashMap<>();
        for (long denomination : DENOMINATIONS) {
            LinearLayout row = horizontal();
            row.setPadding(dp(8), dp(6), dp(8), dp(6));
            row.setBackground(rounded(0xFFFFFFFF, 0xFFE4EAF2, 9));
            LinearLayout.LayoutParams rowLp = lp(-1, -2);
            rowLp.topMargin = dp(5);
            TextView denom = text(currency(denomination), 15, 0xFF152238, true);
            row.addView(denom, new LinearLayout.LayoutParams(0, dp(44), 1.2f));
            EditText qty = compactInput(false);
            qty.setInputType(InputType.TYPE_CLASS_NUMBER);
            qty.setHint("0");
            qty.setText(getBillValue(denomination));
            qty.setGravity(Gravity.CENTER);
            row.addView(qty, new LinearLayout.LayoutParams(0, dp(44), 1));
            TextView sub = text(currency(0), 14, 0xFF64748B, true);
            sub.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            row.addView(sub, new LinearLayout.LayoutParams(0, dp(44), 1.1f));
            content.addView(row, rowLp);
            quantities.put(denomination, qty);
            subtotals.put(denomination, sub);
            qty.addTextChangedListener(watcher(s -> {
                billData.put(denomination, s);
                long count = Math.max(0, parseNumber(s));
                sub.setText(currency(count * denomination));
                updateBillsTotals(subtotals, quantities);
                saveBills();
            }));
        }

        LinearLayout transferCard = vertical();
        transferCard.setPadding(dp(13), dp(13), dp(13), dp(13));
        transferCard.setBackground(rounded(0xFFFFFFFF, 0xFFDCE4EF, 12));
        LinearLayout.LayoutParams transferLp = lp(-1, -2);
        transferLp.topMargin = dp(14);
        content.addView(transferCard, transferLp);
        transferCard.addView(text("Monto total de transferencias", 14, 0xFF152238, true));
        EditText transfer = compactInput(false);
        transfer.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        transfer.setHint("0");
        transfer.setText(getBillValue(-1L));
        LinearLayout.LayoutParams transferInputLp = lp(-1, 48);
        transferInputLp.topMargin = dp(8);
        transferCard.addView(transfer, transferInputLp);

        TextView cash = text("Total en billetes: $0", 14, 0xFF152238, true);
        TextView transfers = text("Total de transferencias: $0", 14, 0xFF152238, true);
        TextView grand = text("TOTAL GENERAL: $0", 17, 0xFF1D4ED8, true);
        LinearLayout totals = vertical();
        totals.setPadding(dp(13), dp(12), dp(13), dp(12));
        totals.setBackground(rounded(0xFFEFF6FF, 0xFFBFDBFE, 12));
        LinearLayout.LayoutParams totalsLp = lp(-1, -2);
        totalsLp.topMargin = dp(10);
        transferCard.addView(totals, totalsLp);
        totals.addView(cash);
        LinearLayout.LayoutParams trLp = lp(-1, -2);
        trLp.topMargin = dp(6);
        totals.addView(transfers, trLp);
        LinearLayout.LayoutParams grLp = lp(-1, -2);
        grLp.topMargin = dp(9);
        totals.addView(grand, grLp);
        transfer.addTextChangedListener(watcher(s -> {
            billData.put(-1L, s);
            updateBillsTotals(subtotals, quantities);
            saveBills();
        }));
        updateBillsTotals(subtotals, quantities);
    }

    private void updateBillsTotals(Map<Long, TextView> subtotals, Map<Long, EditText> quantities) {
        long total = 0;
        for (long d : DENOMINATIONS) {
            String raw = quantities.containsKey(d) ? quantities.get(d).getText().toString() : getBillValue(d);
            long qty = Math.max(0, parseNumber(raw));
            total += qty * d;
            if (subtotals.containsKey(d)) subtotals.get(d).setText(currency(qty * d));
        }
        double transfer = Math.max(0d, parseDecimal(getBillValue(-1L)));
        double grandTotal = total + transfer;
        TextView c = findTextContaining(content, "Total en billetes:");
        TextView t = findTextContaining(content, "Total de transferencias:");
        TextView g = findTextContaining(content, "TOTAL GENERAL:");
        if (c != null) c.setText("Total en billetes: " + currency(total));
        if (t != null) t.setText("Total de transferencias: " + currency(transfer));
        if (g != null) g.setText("TOTAL GENERAL: " + currency(grandTotal));
        footerCaption.setText("Total general");
        footerSub.setText(currency(total) + " en billetes + " + currency(transfer) + " en transferencias");
        footerNumber.setText(currency(total + transfer));
    }

    private TextView findTextContaining(View v, String prefix) {
        if (v instanceof TextView && ((TextView) v).getText().toString().startsWith(prefix)) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findTextContaining(group.getChildAt(i), prefix);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void renderInventory() {
        addHeading(content, "Cuadre de inventario", "Los productos se comparten entre Día 1 y Día 2. El vendido se calcula según las existencias finales.");

        LinearLayout actions = horizontal();
        Button hideToggle = button(showHidden ? "Ocultar inactivos" : "Ver ocultos", false, false);
        hideToggle.setOnClickListener(v -> { showHidden = !showHidden; renderInventory(); });
        Button reset = button("Reiniciar", false, true);
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Reiniciar inventario")
                .setMessage("¿Poner en cero los datos numéricos de los dos días? Se conservarán los productos y sus nombres.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Reiniciar", (d, w) -> {
                    for (Product p : inventory) {
                        resetDay(p.d1);
                        resetDay(p.d2);
                    }
                    saveInventory();
                    renderInventory();
                }).show());
        actions.addView(hideToggle, new LinearLayout.LayoutParams(0, dp(44), 1));
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(0, dp(44), 1);
        resetLp.leftMargin = dp(7);
        actions.addView(reset, resetLp);
        LinearLayout.LayoutParams actionLp = lp(-1, -2);
        actionLp.topMargin = dp(8);
        content.addView(actions, actionLp);

        LinearLayout dayTabs = horizontal();
        dayTabs.setPadding(dp(4), dp(4), dp(4), dp(4));
        dayTabs.setBackground(rounded(0xFFE8EEF7, 0, 11));
        addDayTab(dayTabs, "Día 1", "day1");
        addDayTab(dayTabs, "Día 2 (Traspaso)", "day2");
        addDayTab(dayTabs, "Resumen Final", "summary");
        LinearLayout.LayoutParams dayLp = lp(-1, -2);
        dayLp.topMargin = dp(10);
        content.addView(dayTabs, dayLp);

        if ("summary".equals(activeDay)) {
            renderSummaryCards();
            return;
        }

        List<Product> visible = new ArrayList<>();
        for (Product p : inventory) if (showHidden || !p.hidden) visible.add(p);
        int hiddenCount = 0;
        for (Product p : inventory) if (p.hidden) hiddenCount++;
        hideToggle.setText(showHidden ? "Ocultar inactivos (" + hiddenCount + ")" : "Ver ocultos (" + hiddenCount + ")");
        if (visible.isEmpty()) {
            TextView empty = text(showHidden ? "No hay productos registrados." : "No hay productos visibles. Pulsa «Ver ocultos» para recuperarlos.", 14, 0xFF64748B, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(18), dp(28), dp(18), dp(28));
            content.addView(empty, lp(-1, -2));
        }
        for (Product p : visible) content.addView(productCard(p), lp(-1, -2));

        Button add = button("＋ Añadir producto a este día", true, false);
        add.setOnClickListener(v -> showAddProductDialog());
        LinearLayout.LayoutParams addLp = lp(-1, 50);
        addLp.topMargin = dp(10);
        content.addView(add, addLp);
        updateInventoryFooter();
    }

    private void addDayTab(LinearLayout row, String label, String day) {
        Button b = tabButton(label);
        b.setTextSize(11);
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setBackground(rounded(activeDay.equals(day) ? 0xFF152238 : 0xFFFFFFFF,
                activeDay.equals(day) ? 0xFF152238 : 0xFFDCE4EF, 8));
        b.setTextColor(activeDay.equals(day) ? 0xFFFFFFFF : themeText(0xFF64748B));
        b.setOnClickListener(v -> { activeDay = day; renderInventory(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(46), 1);
        p.leftMargin = dp(2);
        p.rightMargin = dp(2);
        row.addView(b, p);
    }

    private LinearLayout productCard(Product product) {
        ProductViews computed = new ProductViews();
        LinearLayout card = vertical();
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(rounded(product.hidden ? 0xFFF8FAFC : 0xFFFFFFFF, 0xFFDCE4EF, 12));
        LinearLayout.LayoutParams cardLp = lp(-1, -2);
        cardLp.topMargin = dp(9);
        card.setLayoutParams(cardLp);

        LinearLayout top = horizontal();
        EditText name = compactInput(true);
        name.setText(product.name);
        name.setHint("Nombre del producto");
        name.setTextSize(15);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        top.addView(name, new LinearLayout.LayoutParams(0, dp(48), 1));
        CheckBox sale = new CheckBox(this);
        sale.setText("Venta Día");
        sale.setTextSize(11);
        sale.setChecked(product.saleDay);
        top.addView(sale, lp(-2, -2));
        card.addView(top);
        name.addTextChangedListener(watcher(s -> { product.name = s; saveInventory(); }));
        sale.setOnCheckedChangeListener((buttonView, checked) -> {
            product.saleDay = checked;
            saveInventory();
            renderInventory();
        });

        LinearLayout fields = vertical();
        LinearLayout.LayoutParams fieldsLp = lp(-1, -2);
        fieldsLp.topMargin = dp(8);
        card.addView(fields, fieldsLp);
        DayData day = "day1".equals(activeDay) ? product.d1 : product.d2;

        if ("day1".equals(activeDay)) {
            addFieldPair(fields,
                    field("Exist. inicial", day.initial, false, value -> { day.initial = value; refreshProductNumbers(product, computed); }),
                    field("Entradas", day.entries, true, value -> { day.entries = value; refreshProductNumbers(product, computed); }));
        } else {
            LinearLayout initialBlock = vertical();
            initialBlock.addView(text("Exist. inicial (automático)", 11, 0xFF64748B, true));
            TextView initial = text(formatNumber(day2Initial(product)) + "  ·  Auto", 16, 0xFF475569, true);
            initial.setPadding(dp(10), dp(12), dp(10), dp(12));
            initial.setBackground(rounded(0xFFF8FAFC, 0xFFE2E8F0, 8));
            LinearLayout.LayoutParams initialLp = lp(-1, 46);
            initialLp.topMargin = dp(4);
            initialBlock.addView(initial, initialLp);
            addFieldPair(fields, initialBlock,
                    field("Entradas", day.entries, true, value -> { day.entries = value; refreshProductNumbers(product, computed); }));
        }
        LinearLayout finalField = field("Exist. final (opcional)", day.finalOverride, false,
                "day1".equals(activeDay) ? formatNumber(day1Final(product)) : formatNumber(day2Final(product)),
                value -> { day.finalOverride = value; refreshProductNumbers(product, computed); });
        computed.finalOverrideInput = getFieldInput(finalField);
        addFieldPair(fields,
                field("Roturas", day.breaks, false, value -> { day.breaks = value; refreshProductNumbers(product, computed); }),
                finalField);
        addFieldPair(fields,
                field("Precio", priceFor(product, activeDay) == 0 && day.price.isEmpty() ? "" : String.valueOf(priceFor(product, activeDay)), false, value -> { day.price = value; refreshProductNumbers(product, computed); }),
                infoField("El vendido se calcula automáticamente"));

        LinearLayout totals = horizontal();
        totals.setPadding(dp(9), dp(9), dp(9), dp(9));
        totals.setBackground(rounded(0xFFF8FAFC, 0xFFE7EDF5, 9));
        LinearLayout availableBox = vertical();
        availableBox.addView(text("A LA VENTA", 10, 0xFF64748B, true));
        computed.available = text("0", 16, 0xFF152238, true);
        availableBox.addView(computed.available);
        LinearLayout soldBox = vertical();
        soldBox.addView(text("VENDIDO", 10, 0xFF64748B, true));
        computed.sold = text("0", 16, 0xFF0F766E, true);
        soldBox.addView(computed.sold);
        LinearLayout amountBox = vertical();
        amountBox.setGravity(Gravity.RIGHT);
        amountBox.addView(text("IMPORTE", 10, 0xFF64748B, true));
        computed.amount = text("$0", 16, 0xFF1D4ED8, true);
        amountBox.addView(computed.amount);
        totals.addView(availableBox, new LinearLayout.LayoutParams(0, -2, 1));
        totals.addView(soldBox, new LinearLayout.LayoutParams(0, -2, 1));
        totals.addView(amountBox, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams totalLp = lp(-1, -2);
        totalLp.topMargin = dp(9);
        card.addView(totals, totalLp);
        refreshProductNumbers(product, computed);

        LinearLayout actions = horizontal();
        Button hide = button(product.hidden ? "Mostrar" : "Ocultar", false, false);
        hide.setOnClickListener(v -> { product.hidden = !product.hidden; saveInventory(); renderInventory(); });
        Button delete = button("Eliminar", false, true);
        delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Eliminar producto")
                .setMessage("¿Eliminar «" + product.name + "» de los dos días?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    inventory.remove(product);
                    saveInventory();
                    renderInventory();
                }).show());
        actions.addView(hide, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams deleteLp = new LinearLayout.LayoutParams(0, dp(42), 1);
        deleteLp.leftMargin = dp(7);
        actions.addView(delete, deleteLp);
        LinearLayout.LayoutParams actionsLp = lp(-1, -2);
        actionsLp.topMargin = dp(8);
        card.addView(actions, actionsLp);
        return card;
    }

    private LinearLayout field(String label, String value, boolean allowPlus, ValueChanged changed) {
        return field(label, value, allowPlus, "0", changed);
    }

    private LinearLayout field(String label, String value, boolean allowPlus, String hint, ValueChanged changed) {
        LinearLayout box = vertical();
        box.addView(text(label, 11, 0xFF64748B, true));
        EditText input = compactInput(false);
        input.setText(value == null ? "" : value);
        input.setHint(hint);
        input.setInputType(allowPlus ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                : InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setSelectAllOnFocus(false);
        LinearLayout.LayoutParams inputLp = lp(-1, 46);
        inputLp.topMargin = dp(4);
        box.addView(input, inputLp);
        input.addTextChangedListener(watcher(s -> { changed.accept(s); saveInventory(); }));
        return box;
    }

    private EditText getFieldInput(LinearLayout field) {
        for (int i = 0; i < field.getChildCount(); i++) {
            View child = field.getChildAt(i);
            if (child instanceof EditText) return (EditText) child;
        }
        return null;
    }

    private LinearLayout infoField(String label) {
        LinearLayout box = vertical();
        box.addView(text("CÁLCULO", 11, 0xFF64748B, true));
        TextView info = text(label, 12, 0xFF475569, false);
        info.setPadding(dp(8), dp(8), dp(8), dp(8));
        info.setBackground(rounded(0xFFF8FAFC, 0xFFE2E8F0, 8));
        LinearLayout.LayoutParams infoLp = lp(-1, 46);
        infoLp.topMargin = dp(4);
        box.addView(info, infoLp);
        return box;
    }

    private void addFieldPair(LinearLayout parent, View left, View right) {
        LinearLayout row = horizontal();
        row.setGravity(Gravity.TOP);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, -2, 1);
        rightLp.leftMargin = dp(8);
        row.addView(right, rightLp);
        LinearLayout.LayoutParams rowLp = lp(-1, -2);
        rowLp.topMargin = dp(7);
        parent.addView(row, rowLp);
    }

    private void refreshProductNumbers(Product p, ProductViews views) {
        if (views == null || views.available == null) return;
        DayData active = "day1".equals(activeDay) ? p.d1 : p.d2;
        double available = "day1".equals(activeDay) ? day1Available(p)
                : Math.max(0d, day2Initial(p) + sumPlus(p.d2.entries) - parseQuantity(p.d2.breaks));
        // Igual que en el HTML: la existencia final se limita a 0..disponible.
        if (!active.finalOverride.isEmpty()) {
            double bounded = Math.min(available, Math.max(0d, parseQuantity(active.finalOverride)));
            String normalized = decimalString(bounded);
            if (!normalized.equals(active.finalOverride)) {
                active.finalOverride = normalized;
                if (views.finalOverrideInput != null
                        && !normalized.equals(views.finalOverrideInput.getText().toString())) {
                    views.finalOverrideInput.setText(normalized);
                }
            }
        }
        double sold = soldFor(p, activeDay);
        double price = priceFor(p, activeDay);
        views.available.setText(formatNumber(available));
        views.sold.setText(formatNumber(sold));
        views.amount.setText(currency(sold * price));
        updateInventoryFooter();
    }

    private void renderSummaryCards() {
        TextView note = text("Resumen acumulado de los dos días", 13, 0xFF64748B, false);
        LinearLayout.LayoutParams noteLp = lp(-1, -2);
        noteLp.topMargin = dp(10);
        content.addView(note, noteLp);
        double total = 0d;
        for (Product p : inventory) {
            double available1 = day1Available(p);
            double sold1 = soldFor(p, "day1");
            double final1 = day1Final(p);
            double entries2 = sumPlus(p.d2.entries);
            double available2 = p.saleDay ? 0d : Math.max(0d, final1 + entries2 - parseQuantity(p.d2.breaks));
            double sold2 = soldFor(p, "day2");
            double final2 = day2Final(p);
            double cumulativeAvailable = p.saleDay ? 0d : Math.max(0d, available1 + entries2 - parseQuantity(p.d2.breaks));
            double cumulativeSold = sold1 + sold2;
            double amount = sold1 * priceFor(p, "day1") + sold2 * priceFor(p, "day2");
            total += amount;

            LinearLayout card = vertical();
            card.setPadding(dp(12), dp(12), dp(12), dp(12));
            card.setBackground(rounded(0xFFFFFFFF, 0xFFDCE4EF, 12));
            LinearLayout.LayoutParams cardLp = lp(-1, -2);
            cardLp.topMargin = dp(8);
            content.addView(card, cardLp);
            card.addView(text(p.name.isEmpty() ? "(Sin nombre)" : p.name, 15, 0xFF152238, true));
            if (p.saleDay) {
                addSummaryLine(card, "Producto marcado como Venta Día");
            } else {
                addSummaryLine(card, "Inicial Día 1: " + formatNumber(parseQuantity(p.d1.initial)) + " · Entradas Día 1: " + formatNumber(sumPlus(p.d1.entries)));
                addSummaryLine(card, "Disponible Día 1: " + formatNumber(available1) + " · Vendido Día 1: " + formatNumber(sold1));
                addSummaryLine(card, "Final Día 1 / Inicial Día 2: " + formatNumber(final1));
                addSummaryLine(card, "Entradas Día 2: " + formatNumber(entries2) + " · Disponible Día 2: " + formatNumber(available2));
                addSummaryLine(card, "Vendido Día 2: " + formatNumber(sold2) + " · Final Día 2: " + formatNumber(final2));
                addSummaryLine(card, "Disponible acumulado: " + formatNumber(cumulativeAvailable) + " · Vendido acumulado: " + formatNumber(cumulativeSold));
                addSummaryLine(card, "Precio D1: " + currency(priceFor(p, "day1")) + " · Precio D2: " + currency(priceFor(p, "day2")));
            }
            TextView amountText = text("Ventas totales: " + currency(amount), 15, 0xFF1D4ED8, true);
            LinearLayout.LayoutParams amountLp = lp(-1, -2);
            amountLp.topMargin = dp(5);
            card.addView(amountText, amountLp);
        }
        TextView grand = text("TOTAL VENTAS: " + currency(total), 18, 0xFF1D4ED8, true);
        grand.setPadding(dp(14), dp(14), dp(14), dp(14));
        grand.setBackground(rounded(0xFFEFF6FF, 0xFFBFDBFE, 12));
        LinearLayout.LayoutParams grandLp = lp(-1, -2);
        grandLp.topMargin = dp(12);
        content.addView(grand, grandLp);

        Button export = button("↓ Exportar resumen final (.txt)", true, false);
        export.setOnClickListener(v -> startExport());
        LinearLayout.LayoutParams exportLp = lp(-1, 50);
        exportLp.topMargin = dp(9);
        content.addView(export, exportLp);
        footerCaption.setText("Total ventas");
        footerSub.setText("Ventas acumuladas de ambos días");
        footerNumber.setText(currency(total));
    }

    private void addSummaryLine(LinearLayout card, String label) {
        TextView t = text(label, 12, 0xFF475569, false);
        LinearLayout.LayoutParams p = lp(-1, -2);
        p.topMargin = dp(5);
        card.addView(t, p);
    }

    private void updateInventoryFooter() {
        double total = 0;
        for (Product p : inventory) {
            if ("day1".equals(activeDay)) total += soldFor(p, "day1") * priceFor(p, "day1");
            else if ("day2".equals(activeDay)) total += soldFor(p, "day2") * priceFor(p, "day2");
            else total += soldFor(p, "day1") * priceFor(p, "day1") + soldFor(p, "day2") * priceFor(p, "day2");
        }
        footerCaption.setText("Total ventas");
        footerSub.setText("day1".equals(activeDay) ? "Total del Día 1" : ("day2".equals(activeDay) ? "Total del Día 2" : "Ventas acumuladas de ambos días"));
        footerNumber.setText(currency(total));
    }

    private void showAddProductDialog() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("Escribe el nombre aquí");
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        new AlertDialog.Builder(this)
                .setTitle("Agregar producto")
                .setView(input)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Agregar", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Escribe un nombre para el producto.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Product p = new Product();
                    p.id = "prod_" + System.currentTimeMillis();
                    p.name = name;
                    inventory.add(p);
                    saveInventory();
                    renderInventory();
                }).show();
    }

    private void startExport() {
        exportText = buildExportText();
        try {
            if (android.os.Build.VERSION.SDK_INT >= 19) {
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_TITLE, "resumen_inventario.txt");
                startActivityForResult(intent, CREATE_EXPORT);
            } else {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_SUBJECT, "Resumen final de inventario");
                share.putExtra(Intent.EXTRA_TEXT, exportText);
                startActivity(Intent.createChooser(share, "Guardar o compartir resumen"));
            }
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo exportar el resumen.", Toast.LENGTH_LONG).show();
        }
    }
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CREATE_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("No se pudo abrir el archivo");
                out.write(("\uFEFF" + exportText).getBytes("UTF-8"));
                Toast.makeText(this, "Resumen exportado correctamente.", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Error al guardar el resumen: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private String buildExportText() {
        StringBuilder b = new StringBuilder();
        String rule = repeat("═", 62);
        String thin = repeat("─", 62);
        b.append(rule).append('\n').append("                 RESUMEN FINAL DE INVENTARIO\n").append(rule).append('\n');
        b.append("Fecha de exportación: ").append(new java.util.Date()).append("\n\n");
        double grand = 0;
        String[] days = {"day1", "day2"};
        for (int i = 0; i < days.length; i++) {
            String day = days[i];
            b.append(i == 0 ? "DÍA 1\n" : "DÍA 2\n").append(thin).append('\n');
            b.append(String.format(Locale.ROOT, "%-23s%13s%13s%13s%14s%n", "PRODUCTO", "DISPONIBLE", "VENDIDOS", "FINAL", "IMPORTE"));
            double dayTotal = 0;
            for (Product p : inventory) {
                double sold = soldFor(p, day);
                double price = priceFor(p, day);
                double amount = sold * price;
                dayTotal += amount;
                if (sold != 0 || amount != 0 || !p.hidden) {
                    double available = "day1".equals(day) ? day1Available(p)
                            : Math.max(0d, day2Initial(p) + sumPlus(p.d2.entries) - parseQuantity(p.d2.breaks));
                    double fin = "day1".equals(day) ? day1Final(p) : day2Final(p);
                    b.append(String.format(Locale.ROOT, "%-23s%13s%13s%13s%14s%n",
                            clip(p.name, 22), "Disp.: " + formatNumber(available), "Vend.: " + formatNumber(sold),
                            "Final: " + formatNumber(fin), currency(amount)));
                }
            }
            grand += dayTotal;
            b.append(thin).append('\n').append("TOTAL DÍA ").append(i + 1).append(": ").append(currency(dayTotal)).append("\n\n");
        }
        b.append(rule).append('\n').append("TOTAL GENERAL DE VENTAS: ").append(currency(grand)).append('\n').append(rule).append("\n\n");
        b.append("Nota: disponible = inicial del día + entradas del día - roturas. Vendido = disponible - existencia final.\n");
        b.append("El final del Día 1 pasa a ser el inicial del Día 2. Las entradas del Día 2 se suman una sola vez.\n");
        b.append("Disponible acumulado = disponible del Día 1 + entradas del Día 2 - roturas del Día 2.\n");
        b.append("Los datos originales permanecen guardados en este dispositivo.\n");
        return b.toString();
    }

    private String clip(String s, int max) { return s == null ? "" : (s.length() > max ? s.substring(0, max) : s); }
    private String repeat(String s, int n) { StringBuilder b = new StringBuilder(); for (int i = 0;i<n;i++) b.append(s); return b.toString(); }

    private EditText compactInput(boolean name) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(name ? 15 : 14);
        e.setTextColor(themeText(0xFF152238));
        e.setPadding(dp(9), dp(7), dp(9), dp(7));
        e.setBackground(rounded(0xFFFFFFFF, 0xFFCBD5E1, 8));
        e.setSelectAllOnFocus(false);
        return e;
    }

    private void addHeading(LinearLayout parent, String title, String subtitle) {
        TextView h = text(title, 21, 0xFF152238, true);
        parent.addView(h, lp(-1, -2));
        TextView hint = text(subtitle, 12, 0xFF64748B, false);
        LinearLayout.LayoutParams p = lp(-1, -2);
        p.topMargin = dp(4);
        parent.addView(hint, p);
    }

    private TextWatcher watcher(ValueChanged callback) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { callback.accept(s.toString()); }
            @Override public void afterTextChanged(Editable s) { }
        };
    }

    private void resetDay(DayData d) {
        d.initial = "0";
        d.entries = "0";
        d.breaks = "0";
        d.sold = "0";
        d.price = "0";
        d.finalOverride = "0";
    }

    private int parseNumber(String value) {
        if (value == null || value.trim().isEmpty()) return 0;
        try { return (int) Math.round(Double.parseDouble(value.trim().replace(',', '.'))); }
        catch (Exception e) { return 0; }
    }

    private double parseQuantity(String value) {
        return Math.max(0d, parseDecimal(value));
    }

    private String decimalString(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0000001d) return Long.toString(Math.round(value));
        return Double.toString(value);
    }

    private double sumPlus(String value) {
        if (value == null || value.trim().isEmpty()) return 0d;
        double sum = 0d;
        for (String part : value.split("\\+")) sum += parseQuantity(part.trim());
        return sum;
    }

    private double day1Available(Product p) {
        if (p.saleDay) return 0d;
        return Math.max(0d, parseQuantity(p.d1.initial) + sumPlus(p.d1.entries) - parseQuantity(p.d1.breaks));
    }

    private double day1Final(Product p) {
        if (p.saleDay) return 0d;
        double available = day1Available(p);
        if (!p.d1.finalOverride.isEmpty()) return Math.min(available, Math.max(0d, parseQuantity(p.d1.finalOverride)));
        return Math.max(0d, available - parseQuantity(p.d1.sold));
    }

    private double day2Initial(Product p) { return p.saleDay ? 0d : day1Final(p); }

    private double day2Final(Product p) {
        if (p.saleDay) return 0d;
        double available = Math.max(0d, day2Initial(p) + sumPlus(p.d2.entries) - parseQuantity(p.d2.breaks));
        if (!p.d2.finalOverride.isEmpty()) return Math.min(available, Math.max(0d, parseQuantity(p.d2.finalOverride)));
        return Math.max(0d, available - parseQuantity(p.d2.sold));
    }

    private double soldFor(Product p, String day) {
        if (p.saleDay) return 0d;
        DayData d = "day1".equals(day) ? p.d1 : p.d2;
        double available = "day1".equals(day) ? day1Available(p)
                : Math.max(0d, day2Initial(p) + sumPlus(d.entries) - parseQuantity(d.breaks));
        if (!d.finalOverride.isEmpty()) return Math.max(0d, available - Math.min(available, Math.max(0d, parseQuantity(d.finalOverride))));
        return Math.max(0d, parseQuantity(d.sold));
    }

    private double priceFor(Product p, String day) {
        DayData d = "day1".equals(day) ? p.d1 : p.d2;
        if (!d.price.isEmpty()) return Math.max(0d, parseDecimal(d.price));
        return Math.max(0d, parseDecimal(p.d1.price));
    }

    private double parseDecimal(String value) {
        if (value == null || value.trim().isEmpty()) return 0d;
        try { return Double.parseDouble(value.trim().replace(',', '.')); }
        catch (Exception e) { return 0d; }
    }

    private String formatNumber(double value) { return numberFormat.format(value); }
    private String currency(long value) { return "$" + numberFormat.format(value); }
    private String currency(double value) { return "$" + numberFormat.format(value); }

    private void loadData() {
        String billJson = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_BILLS, null);
        if (billJson != null) {
            try {
                JSONObject o = new JSONObject(billJson);
                Iterator<String> keys = o.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    try { billData.put(Long.parseLong(k), o.optString(k, "")); } catch (Exception ignored) { }
                }
            } catch (JSONException ignored) { }
        }
        String invJson = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_INVENTORY, null);
        if (invJson != null) {
            try {
                JSONArray array = new JSONArray(invJson);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject o = array.optJSONObject(i);
                    if (o != null) inventory.add(Product.fromJson(o));
                }
            } catch (JSONException ignored) { }
        } else {
            seedInventory();
            saveInventory();
        }
    }

    private void saveBills() {
        JSONObject o = new JSONObject();
        try { for (Map.Entry<Long, String> e : billData.entrySet()) o.put(String.valueOf(e.getKey()), e.getValue()); }
        catch (JSONException ignored) { }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_BILLS, o.toString()).apply();
    }

    private void saveInventory() {
        JSONArray array = new JSONArray();
        for (Product p : inventory) array.put(p.toJson());
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_INVENTORY, array.toString()).apply();
    }

    private void seedInventory() {
        inventory.clear();
        inventory.add(seed("seed1", "DETERG. A CORONEL", false, "59", "413+604", "", "1020", "450"));
        inventory.add(seed("seed2", "DETERG. SELLADO (2L)", false, "4", "20", "", "22", "1200"));
        inventory.add(seed("seed3", "BOLSAS NAYLON", false, "81", "", "", "3", "15"));
        inventory.add(seed("seed4", "FRIEGA SUELO", false, "", "35", "", "35", "350"));
        inventory.add(seed("seed5", "DETERG. COLORADO", false, "", "50", "", "50", "350"));
        inventory.add(seed("seed6", "CHAMPU Y SAL", false, "", "39", "", "39", "300"));
        inventory.add(seed("seed7", "DETERG. MULTIUSO", false, "", "51", "", "36", "550"));
        inventory.add(seed("seed8", "PIZZAS", true, "0", "0", "0", "113", "350"));
        inventory.add(seed("seed9", "AGRECIADOS", true, "0", "0", "0", "6", "100"));
        inventory.add(seed("seed10", "GEL DE BAÑO", false, "", "96", "", "96", "280"));
    }

    private Product seed(String id, String name, boolean saleDay, String initial, String entries, String breaks, String sold, String price) {
        Product p = new Product();
        p.id = id;
        p.name = name;
        p.saleDay = saleDay;
        p.d1.initial = initial;
        p.d1.entries = entries;
        p.d1.breaks = breaks;
        p.d1.sold = sold;
        p.d1.price = price;
        return p;
    }
}

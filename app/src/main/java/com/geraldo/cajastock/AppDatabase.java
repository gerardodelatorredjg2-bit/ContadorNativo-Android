package com.geraldo.cajastock;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Almacenamiento local privado. No se precargan productos ni datos de demostración.
 */
public final class AppDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "caja_stock_local.db";
    private static final int DB_VERSION = 2;

    public static final long[] DENOMINATIONS = {20000, 10000, 5000, 2000, 1000, 500, 200, 100, 50, 20, 10, 5};

    public static final class Product {
        public long id;
        public String name = "";
        public String category = "";
        public String unit = "ud";
        public String barcode = "";
        public double price;
        public double costPrice;
        public double minStock;
        public double stock;
    }

    public static final class Shift {
        public long id;
        public int number;
        public long startedAt;
        public long endedAt;
        public String status = "OPEN";
        public double transferTotal;
        public double cashTotal;
        public double grandTotal;
        public double inventorySales;
    }

    public static final class ShiftLine {
        public long productId;
        public String name = "";
        public String category = "";
        public String unit = "ud";
        public double opening;
        public double entries;
        public double breaks;
        public double finalStock;
        public boolean counted;
        public double sold;
        public double price;
        public double amount;
    }

    public static final class SaleLineInput {
        public long productId;
        public double quantity;
        public double unitPrice;
        public SaleLineInput(long productId, double quantity, double unitPrice) {
            this.productId = productId;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }
    }

    public static final class PurchaseLineInput {
        public long productId;
        public double quantity;
        public double unitCost;
        public PurchaseLineInput(long productId, double quantity, double unitCost) {
            this.productId = productId;
            this.quantity = quantity;
            this.unitCost = unitCost;
        }
    }

    public static final class TransactionSummary {
        public long id;
        public long createdAt;
        public String party = "";
        public double total;
        public double cash;
        public double transfer;
        public double balance;
    }

    public static final class Movement {
        public String productName = "";
        public String type = "";
        public double quantity;
        public double before;
        public double after;
        public String note = "";
        public long createdAt;
    }

    public AppDatabase(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE products (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "name TEXT NOT NULL," +
                "category TEXT NOT NULL DEFAULT ''," +
                "unit TEXT NOT NULL DEFAULT 'ud'," +
                "barcode TEXT NOT NULL DEFAULT ''," +
                "price REAL NOT NULL DEFAULT 0," +
                "min_stock REAL NOT NULL DEFAULT 0," +
                "stock REAL NOT NULL DEFAULT 0," +
                "cost_price REAL NOT NULL DEFAULT 0," +
                "active INTEGER NOT NULL DEFAULT 1," +
                "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE shifts (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "number INTEGER NOT NULL," +
                "started_at INTEGER NOT NULL," +
                "ended_at INTEGER NOT NULL DEFAULT 0," +
                "status TEXT NOT NULL," +
                "transfer_total REAL NOT NULL DEFAULT 0," +
                "cash_total REAL NOT NULL DEFAULT 0," +
                "grand_total REAL NOT NULL DEFAULT 0," +
                "inventory_sales REAL NOT NULL DEFAULT 0," +
                "note TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE TABLE shift_items (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "shift_id INTEGER NOT NULL," +
                "product_id INTEGER NOT NULL," +
                "product_name TEXT NOT NULL," +
                "category TEXT NOT NULL DEFAULT ''," +
                "unit TEXT NOT NULL DEFAULT 'ud'," +
                "opening_stock REAL NOT NULL DEFAULT 0," +
                "entries REAL NOT NULL DEFAULT 0," +
                "breaks REAL NOT NULL DEFAULT 0," +
                "final_stock REAL," +
                "counted INTEGER NOT NULL DEFAULT 0," +
                "sold REAL NOT NULL DEFAULT 0," +
                "price REAL NOT NULL DEFAULT 0," +
                "amount REAL NOT NULL DEFAULT 0," +
                "UNIQUE(shift_id, product_id))");
        db.execSQL("CREATE TABLE bill_counts (" +
                "shift_id INTEGER NOT NULL," +
                "denomination INTEGER NOT NULL," +
                "quantity INTEGER NOT NULL DEFAULT 0," +
                "PRIMARY KEY(shift_id, denomination))");
        db.execSQL("CREATE TABLE movements (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "shift_id INTEGER NOT NULL," +
                "product_id INTEGER NOT NULL," +
                "product_name TEXT NOT NULL," +
                "type TEXT NOT NULL," +
                "quantity REAL NOT NULL," +
                "before_qty REAL NOT NULL," +
                "after_qty REAL NOT NULL," +
                "note TEXT NOT NULL DEFAULT ''," +
                "created_at INTEGER NOT NULL)");
        createBusinessTables(db);
    }

    private void createBusinessTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS sales (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "shift_id INTEGER NOT NULL," +
                "created_at INTEGER NOT NULL," +
                "customer TEXT NOT NULL DEFAULT ''," +
                "total REAL NOT NULL," +
                "cash_amount REAL NOT NULL DEFAULT 0," +
                "transfer_amount REAL NOT NULL DEFAULT 0," +
                "note TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE TABLE IF NOT EXISTS sale_items (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "sale_id INTEGER NOT NULL," +
                "product_id INTEGER NOT NULL," +
                "product_name TEXT NOT NULL," +
                "unit TEXT NOT NULL," +
                "quantity REAL NOT NULL," +
                "unit_price REAL NOT NULL," +
                "unit_cost REAL NOT NULL DEFAULT 0," +
                "line_total REAL NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS purchases (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "shift_id INTEGER NOT NULL," +
                "created_at INTEGER NOT NULL," +
                "supplier TEXT NOT NULL DEFAULT ''," +
                "total REAL NOT NULL," +
                "cash_paid REAL NOT NULL DEFAULT 0," +
                "transfer_paid REAL NOT NULL DEFAULT 0," +
                "balance REAL NOT NULL DEFAULT 0," +
                "note TEXT NOT NULL DEFAULT '')");
        db.execSQL("CREATE TABLE IF NOT EXISTS purchase_items (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "purchase_id INTEGER NOT NULL," +
                "product_id INTEGER NOT NULL," +
                "product_name TEXT NOT NULL," +
                "unit TEXT NOT NULL," +
                "quantity REAL NOT NULL," +
                "unit_cost REAL NOT NULL," +
                "line_total REAL NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sales_shift ON sales(shift_id, created_at)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_purchases_shift ON purchases(shift_id, created_at)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE products ADD COLUMN cost_price REAL NOT NULL DEFAULT 0");
            createBusinessTables(db);
        }
    }

    public synchronized long ensureOpenShift() {
        SQLiteDatabase db = getWritableDatabase();
        long id = findOpenShift(db);
        return id > 0 ? id : createShift(db);
    }

    private long findOpenShift(SQLiteDatabase db) {
        try (Cursor c = db.rawQuery("SELECT id FROM shifts WHERE status='OPEN' ORDER BY id DESC LIMIT 1", null)) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    private long createShift(SQLiteDatabase db) {
        int next = 1;
        try (Cursor c = db.rawQuery("SELECT COALESCE(MAX(number),0)+1 FROM shifts", null)) {
            if (c.moveToFirst()) next = c.getInt(0);
        }
        ContentValues shift = new ContentValues();
        shift.put("number", next);
        shift.put("started_at", System.currentTimeMillis());
        shift.put("status", "OPEN");
        long shiftId = db.insertOrThrow("shifts", null, shift);

        try (Cursor c = db.rawQuery("SELECT id,name,category,unit,stock,price FROM products WHERE active=1 ORDER BY name COLLATE NOCASE", null)) {
            while (c.moveToNext()) {
                ContentValues line = new ContentValues();
                line.put("shift_id", shiftId);
                line.put("product_id", c.getLong(0));
                line.put("product_name", c.getString(1));
                line.put("category", c.getString(2));
                line.put("unit", c.getString(3));
                line.put("opening_stock", c.getDouble(4));
                line.put("price", c.getDouble(5));
                db.insertOrThrow("shift_items", null, line);
            }
        }
        return shiftId;
    }

    public synchronized Shift getCurrentShift() {
        ensureOpenShift();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,number,started_at,ended_at,status,transfer_total,cash_total,grand_total,inventory_sales " +
                        "FROM shifts WHERE status='OPEN' ORDER BY id DESC LIMIT 1", null)) {
            return c.moveToFirst() ? readShift(c) : null;
        }
    }

    public synchronized Shift getShift(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,number,started_at,ended_at,status,transfer_total,cash_total,grand_total,inventory_sales FROM shifts WHERE id=?",
                new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? readShift(c) : null;
        }
    }

    private Shift readShift(Cursor c) {
        Shift s = new Shift();
        s.id = c.getLong(0);
        s.number = c.getInt(1);
        s.startedAt = c.getLong(2);
        s.endedAt = c.getLong(3);
        s.status = c.getString(4);
        s.transferTotal = c.getDouble(5);
        s.cashTotal = c.getDouble(6);
        s.grandTotal = c.getDouble(7);
        s.inventorySales = c.getDouble(8);
        return s;
    }

    public synchronized List<Shift> getClosedShifts() {
        List<Shift> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,number,started_at,ended_at,status,transfer_total,cash_total,grand_total,inventory_sales " +
                        "FROM shifts WHERE status='CLOSED' ORDER BY ended_at DESC,id DESC", null)) {
            while (c.moveToNext()) list.add(readShift(c));
        }
        return list;
    }

    public synchronized List<Product> getProducts(String search) {
        List<Product> list = new ArrayList<>();
        String q = search == null ? "" : search.trim();
        String pattern = "%" + q + "%";
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,name,category,unit,barcode,price,cost_price,min_stock,stock FROM products " +
                        "WHERE active=1 AND (?='' OR name LIKE ? OR category LIKE ? OR barcode LIKE ?) " +
                        "ORDER BY name COLLATE NOCASE",
                new String[]{q, pattern, pattern, pattern})) {
            while (c.moveToNext()) {
                Product p = new Product();
                p.id = c.getLong(0);
                p.name = c.getString(1);
                p.category = c.getString(2);
                p.unit = c.getString(3);
                p.barcode = c.getString(4);
                p.price = c.getDouble(5);
                p.costPrice = c.getDouble(6);
                p.minStock = c.getDouble(7);
                p.stock = c.getDouble(8);
                list.add(p);
            }
        }
        return list;
    }

    public synchronized Product getProduct(long id) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,name,category,unit,barcode,price,cost_price,min_stock,stock FROM products WHERE id=? AND active=1",
                new String[]{String.valueOf(id)})) {
            if (!c.moveToFirst()) return null;
            Product p = new Product();
            p.id = c.getLong(0);
            p.name = c.getString(1);
            p.category = c.getString(2);
            p.unit = c.getString(3);
            p.barcode = c.getString(4);
            p.price = c.getDouble(5);
            p.costPrice = c.getDouble(6);
            p.minStock = c.getDouble(7);
            p.stock = c.getDouble(8);
            return p;
        }
    }

    public synchronized long addProduct(String name, String category, String unit, String barcode,
                                        double price, double costPrice, double minStock, double initialStock) {
        long shiftId = ensureOpenShift();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put("name", name.trim());
            values.put("category", clean(category));
            values.put("unit", clean(unit).isEmpty() ? "ud" : clean(unit));
            values.put("barcode", clean(barcode));
            values.put("price", Math.max(0, price));
            values.put("cost_price", Math.max(0, costPrice));
            values.put("min_stock", Math.max(0, minStock));
            values.put("stock", Math.max(0, initialStock));
            values.put("created_at", System.currentTimeMillis());
            long id = db.insertOrThrow("products", null, values);

            ContentValues line = new ContentValues();
            line.put("shift_id", shiftId);
            line.put("product_id", id);
            line.put("product_name", name.trim());
            line.put("category", clean(category));
            line.put("unit", clean(unit).isEmpty() ? "ud" : clean(unit));
            line.put("opening_stock", Math.max(0, initialStock));
            line.put("price", Math.max(0, price));
            db.insertOrThrow("shift_items", null, line);

            if (initialStock > 0) {
                addMovement(db, shiftId, id, name, "APERTURA", initialStock, 0, initialStock, "Existencia inicial");
            }
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }

    public synchronized void updateProduct(Product p) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("name", p.name.trim());
            v.put("category", clean(p.category));
            v.put("unit", clean(p.unit).isEmpty() ? "ud" : clean(p.unit));
            v.put("barcode", clean(p.barcode));
            v.put("price", Math.max(0, p.price));
            v.put("cost_price", Math.max(0, p.costPrice));
            v.put("min_stock", Math.max(0, p.minStock));
            db.update("products", v, "id=?", new String[]{String.valueOf(p.id)});

            ContentValues line = new ContentValues();
            line.put("product_name", p.name.trim());
            line.put("category", clean(p.category));
            line.put("unit", clean(p.unit).isEmpty() ? "ud" : clean(p.unit));
            line.put("price", Math.max(0, p.price));
            db.update("shift_items", line, "shift_id=? AND product_id=?",
                    new String[]{String.valueOf(ensureOpenShift()), String.valueOf(p.id)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized void archiveProduct(long productId) {
        ContentValues v = new ContentValues();
        v.put("active", 0);
        getWritableDatabase().update("products", v, "id=?", new String[]{String.valueOf(productId)});
    }

    public synchronized String recordMovement(long productId, String type, double quantity, String note) {
        if (!(quantity > 0) || Double.isNaN(quantity) || Double.isInfinite(quantity)) return "Introduce una cantidad válida.";
        long shiftId = ensureOpenShift();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Product p = getProduct(productId);
            if (p == null) return "El producto ya no está disponible.";
            double before = p.stock;
            double after;
            if ("ENTRADA".equals(type)) after = before + quantity;
            else if ("MERMA".equals(type)) {
                if (quantity > before + 0.0000001d) return "La merma no puede superar el stock disponible.";
                after = Math.max(0d, before - quantity);
            } else return "Tipo de movimiento no válido.";

            ContentValues stock = new ContentValues();
            stock.put("stock", after);
            db.update("products", stock, "id=?", new String[]{String.valueOf(productId)});

            String column = "ENTRADA".equals(type) ? "entries" : "breaks";
            db.execSQL("UPDATE shift_items SET " + column + "=" + column + "+?, counted=0, final_stock=NULL " +
                            "WHERE shift_id=? AND product_id=?",
                    new Object[]{quantity, shiftId, productId});
            addMovement(db, shiftId, productId, p.name, type, quantity, before, after, note);
            db.setTransactionSuccessful();
            return "";
        } finally {
            db.endTransaction();
        }
    }

    public synchronized String setPhysicalCount(long productId, double countedStock) {
        if (countedStock < 0 || Double.isNaN(countedStock) || Double.isInfinite(countedStock)) return "Introduce una existencia válida.";
        long shiftId = ensureOpenShift();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Product p = getProduct(productId);
            if (p == null) return "El producto ya no está disponible.";
            double before = p.stock;
            ContentValues stock = new ContentValues();
            stock.put("stock", countedStock);
            db.update("products", stock, "id=?", new String[]{String.valueOf(productId)});

            ContentValues line = new ContentValues();
            line.put("final_stock", countedStock);
            line.put("counted", 1);
            db.update("shift_items", line, "shift_id=? AND product_id=?",
                    new String[]{String.valueOf(shiftId), String.valueOf(productId)});
            addMovement(db, shiftId, productId, p.name, "CONTEO", countedStock - before, before, countedStock, "Conteo físico");
            db.setTransactionSuccessful();
            return "";
        } finally {
            db.endTransaction();
        }
    }

    private void addMovement(SQLiteDatabase db, long shiftId, long productId, String name,
                             String type, double quantity, double before, double after, String note) {
        ContentValues v = new ContentValues();
        v.put("shift_id", shiftId);
        v.put("product_id", productId);
        v.put("product_name", name);
        v.put("type", type);
        v.put("quantity", quantity);
        v.put("before_qty", before);
        v.put("after_qty", after);
        v.put("note", clean(note));
        v.put("created_at", System.currentTimeMillis());
        db.insert("movements", null, v);
    }

    public synchronized List<Movement> getRecentMovements(int limit) {
        List<Movement> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT product_name,type,quantity,before_qty,after_qty,note,created_at " +
                        "FROM movements ORDER BY created_at DESC,id DESC LIMIT ?",
                new String[]{String.valueOf(Math.max(1, limit))})) {
            while (c.moveToNext()) {
                Movement m = new Movement();
                m.productName = c.getString(0);
                m.type = c.getString(1);
                m.quantity = c.getDouble(2);
                m.before = c.getDouble(3);
                m.after = c.getDouble(4);
                m.note = c.getString(5);
                m.createdAt = c.getLong(6);
                list.add(m);
            }
        }
        return list;
    }

    public synchronized int getProductCount() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM products WHERE active=1", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public synchronized int getLowStockCount() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM products WHERE active=1 AND min_stock>0 AND stock<=min_stock", null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public synchronized int getUncountedCount(long shiftId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM shift_items si INNER JOIN products p ON p.id=si.product_id " +
                        "WHERE si.shift_id=? AND p.active=1 AND si.counted=0",
                new String[]{String.valueOf(shiftId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public synchronized int getBillQuantity(long shiftId, long denomination) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT quantity FROM bill_counts WHERE shift_id=? AND denomination=?",
                new String[]{String.valueOf(shiftId), String.valueOf(denomination)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public synchronized void setBillQuantity(long shiftId, long denomination, int quantity) {
        ContentValues v = new ContentValues();
        v.put("shift_id", shiftId);
        v.put("denomination", denomination);
        v.put("quantity", Math.max(0, quantity));
        getWritableDatabase().insertWithOnConflict("bill_counts", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized double getCashTotal(long shiftId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(denomination*quantity),0) FROM bill_counts WHERE shift_id=?",
                new String[]{String.valueOf(shiftId)})) {
            return c.moveToFirst() ? c.getDouble(0) : 0d;
        }
    }

    public synchronized void setTransferTotal(long shiftId, double amount) {
        ContentValues v = new ContentValues();
        v.put("transfer_total", Math.max(0, amount));
        getWritableDatabase().update("shifts", v, "id=? AND status='OPEN'", new String[]{String.valueOf(shiftId)});
    }

    public synchronized List<ShiftLine> getShiftLines(long shiftId) {
        List<ShiftLine> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT product_id,product_name,category,unit,opening_stock,entries,breaks,final_stock,counted,sold,price,amount " +
                        "FROM shift_items WHERE shift_id=? ORDER BY product_name COLLATE NOCASE",
                new String[]{String.valueOf(shiftId)})) {
            while (c.moveToNext()) {
                ShiftLine x = new ShiftLine();
                x.productId = c.getLong(0);
                x.name = c.getString(1);
                x.category = c.getString(2);
                x.unit = c.getString(3);
                x.opening = c.getDouble(4);
                x.entries = c.getDouble(5);
                x.breaks = c.getDouble(6);
                x.finalStock = c.isNull(7) ? 0d : c.getDouble(7);
                x.counted = c.getInt(8) != 0;
                x.sold = c.getDouble(9);
                x.price = c.getDouble(10);
                x.amount = c.getDouble(11);
                list.add(x);
            }
        }
        return list;
    }

    public synchronized long closeCurrentShift() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        long closedId = 0;
        try {
            long shiftId = findOpenShift(db);
            if (shiftId == 0) shiftId = createShift(db);
            closedId = shiftId;

            double inventorySales = 0d;
            try (Cursor c = db.rawQuery(
                    "SELECT si.product_id,si.opening_stock,si.entries,si.breaks,si.counted,si.price,p.stock,p.name,p.category,p.unit " +
                            "FROM shift_items si INNER JOIN products p ON p.id=si.product_id WHERE si.shift_id=?",
                    new String[]{String.valueOf(shiftId)})) {
                while (c.moveToNext()) {
                    long productId = c.getLong(0);
                    double opening = c.getDouble(1);
                    double entries = c.getDouble(2);
                    double breaks = c.getDouble(3);
                    boolean counted = c.getInt(4) != 0;
                    double price = c.getDouble(5);
                    double physicalStock = c.getDouble(6);
                    String name = c.getString(7);
                    String category = c.getString(8);
                    String unit = c.getString(9);
                    double available = Math.max(0d, opening + entries - breaks);
                    double finalStock = physicalStock;
                    double sold = counted ? Math.max(0d, available - finalStock) : 0d;
                    double amount = sold * price;
                    inventorySales += amount;

                    ContentValues line = new ContentValues();
                    line.put("product_name", name);
                    line.put("category", category);
                    line.put("unit", unit);
                    line.put("final_stock", finalStock);
                    line.put("sold", sold);
                    line.put("amount", amount);
                    db.update("shift_items", line, "shift_id=? AND product_id=?",
                            new String[]{String.valueOf(shiftId), String.valueOf(productId)});
                }
            }

            double cash = 0d;
            try (Cursor c = db.rawQuery(
                    "SELECT COALESCE(SUM(denomination*quantity),0) FROM bill_counts WHERE shift_id=?",
                    new String[]{String.valueOf(shiftId)})) {
                if (c.moveToFirst()) cash = c.getDouble(0);
            }
            double transfers = 0d;
            try (Cursor c = db.rawQuery("SELECT transfer_total FROM shifts WHERE id=?", new String[]{String.valueOf(shiftId)})) {
                if (c.moveToFirst()) transfers = c.getDouble(0);
            }
            ContentValues close = new ContentValues();
            close.put("ended_at", System.currentTimeMillis());
            close.put("status", "CLOSED");
            close.put("cash_total", cash);
            close.put("transfer_total", transfers);
            close.put("grand_total", cash + transfers);
            close.put("inventory_sales", inventorySales);
            db.update("shifts", close, "id=?", new String[]{String.valueOf(shiftId)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        // El turno siguiente arranca con el stock que quedó en el catálogo.
        ensureOpenShift();
        return closedId;
    }

    public synchronized String buildReport(long shiftId) {
        Shift shift = getShift(shiftId);
        if (shift == null) return "No se encontró el turno.";
        StringBuilder b = new StringBuilder();
        b.append("CAJA & STOCK\n");
        b.append("CIERRE DE TURNO #").append(shift.number).append("\n");
        java.text.SimpleDateFormat dateFormat = new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.ROOT);
        b.append("Inicio: ").append(dateFormat.format(new java.util.Date(shift.startedAt))).append("\n");
        b.append("Cierre: ").append(dateFormat.format(new java.util.Date(shift.endedAt))).append("\n\n");
        b.append("DINERO CONTADO\n");
        for (long d : DENOMINATIONS) {
            int q = getBillQuantity(shiftId, d);
            if (q > 0) b.append("$").append(d).append(" x ").append(q).append(" = $").append(d * q).append("\n");
        }
        b.append("Efectivo: $").append(shift.cashTotal).append("\n");
        b.append("Transferencias: $").append(shift.transferTotal).append("\n");
        b.append("Total dinero contado: $").append(shift.grandTotal).append("\n\n");
        b.append("RESUMEN DE INVENTARIO\n");
        b.append("Producto | Inicial | Entradas | Mermas | Final | Vendido | Precio | Importe\n");
        for (ShiftLine x : getShiftLines(shiftId)) {
            b.append(x.name).append(" | ").append(x.opening).append(" | ").append(x.entries).append(" | ")
                    .append(x.breaks).append(" | ").append(x.finalStock).append(" | ").append(x.sold)
                    .append(" | ").append(x.price).append(" | ").append(x.amount)
                    .append(x.counted ? "" : " | SIN CONTEO FÍSICO").append("\n");
        }
        b.append("\nVentas estimadas por inventario: $").append(shift.inventorySales).append("\n");
        b.append("El cálculo de vendidos solo se confirma en productos con conteo físico registrado.\n");
        return b.toString();
    }

    public synchronized void resetAllData() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("movements", null, null);
            db.delete("bill_counts", null, null);
            db.delete("shift_items", null, null);
            db.delete("shifts", null, null);
            db.delete("products", null, null);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        ensureOpenShift();
    }

    private String clean(String s) { return s == null ? "" : s.trim(); }
}

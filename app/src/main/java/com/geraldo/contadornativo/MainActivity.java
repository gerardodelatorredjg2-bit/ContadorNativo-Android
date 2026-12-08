package com.geraldo.contadornativo;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.Gravity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.View;
import android.widget.*;
import android.text.Editable;
import android.text.TextWatcher;
import java.util.*;

public class MainActivity extends Activity {
    private final int[] bills={100,50,20,10,5,1};
    private final EditText[] counts=new EditText[bills.length];
    private TextView totalView;
    private SharedPreferences prefs;
    private LinearLayout root;
    private final ArrayList<EditText[]> products=new ArrayList<>();
    private final String[] initial={"Producto 1","Producto 2","Producto 3","Producto 4","Producto 5","Producto 6","Producto 7","Producto 8","Producto 9","Producto 10"};

    @Override public void onCreate(Bundle b){super.onCreate(b); prefs=getSharedPreferences("contador",MODE_PRIVATE); build();}
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(0xff202938);return t;}
    private EditText input(String hint,String key){EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(16);e.setHint(hint);e.setInputType(2);e.setText(prefs.getString(key,""));e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){prefs.edit().putString(key,s.toString()).apply();updateTotal();} public void afterTextChanged(Editable x){}});return e;}
    private void build(){
        ScrollView sc=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(18),dp(18),dp(28));root.setBackgroundColor(0xfff3f5f8);sc.addView(root);setContentView(sc);
        TextView title=label("CONTADOR Y CUADRE",24);title.setTypeface(null,Typeface.BOLD);root.addView(title);
        TextView sub=label("Control de billetes, inventario y traspasos",14);sub.setPadding(0,dp(4),0,dp(18));root.addView(sub);
        section("CONTADOR DE BILLETES");
        for(int i=0;i<bills.length;i++){LinearLayout row=new LinearLayout(this);row.setGravity( Gravity.CENTER_VERTICAL );row.setPadding(0,dp(2),0,dp(2));TextView v=label("$"+bills[i],18);v.setTypeface(null,Typeface.BOLD);row.addView(v,new LinearLayout.LayoutParams(0,dp(52),1));EditText e=input("Cantidad","bill_"+bills[i]);e.setHint("0");row.addView(e,new LinearLayout.LayoutParams(dp(120),dp(52)));counts[i]=e;root.addView(row);}
        totalView=label("TOTAL: $0",23);totalView.setTypeface(null,Typeface.BOLD);totalView.setPadding(0,dp(12),0,dp(18));root.addView(totalView);updateTotal();
        section("INVENTARIO — DÍA 1 Y DÍA 2");
        TextView note=label("Introduce el producto, las existencias iniciales y las cantidades vendidas. Los datos se guardan automáticamente.",13);root.addView(note);
        for(int i=0;i<initial.length;i++) addProduct(initial[i],i);
        Button add=new Button(this);add.setText("＋ Añadir producto");add.setOnClickListener(v->addProduct("Nuevo producto",products.size()));root.addView(add);
        Button summary=new Button(this);summary.setText("Ver resumen");summary.setOnClickListener(v->showSummary());root.addView(summary);
        Button clear=new Button(this);clear.setText("Limpiar contador de billetes");clear.setOnClickListener(v->{for(EditText e:counts)e.setText("");});root.addView(clear);
    }
    private void section(String s){TextView t=label(s,17);t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(18),0,dp(8));root.addView(t);}
    private void addProduct(String name,int idx){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(12),dp(8),dp(12),dp(10));box.setBackgroundColor(0xffffffff);
        TextView title=label(name,16);title.setTypeface(null,Typeface.BOLD);box.addView(title);
        EditText[] row=new EditText[4];String[] names={"Existencia día 1","Vendidos día 1","Existencia día 2","Vendidos día 2"};
        for(int j=0;j<4;j++){row[j]=input(names[j], "p"+idx+"_"+j);box.addView(row[j]);}
        TextView calc=label("",13);box.addView(calc);
        Runnable update=()->{int a=num(row[0]),b=num(row[1]),c=num(row[2]),d=num(row[3]);calc.setText("Disponible D1: "+Math.max(0,a-b)+"  •  Final D2: "+Math.max(0,c-d));};
        for(EditText e:row)e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){update.run();}public void afterTextChanged(Editable e){}});
        update.run();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,dp(8));root.addView(box,lp);products.add(row);
    }
    private int num(EditText e){try{return Integer.parseInt(e.getText().toString().trim());}catch(Exception x){return 0;}}
    private void updateTotal(){if(totalView==null)return;long total=0;for(int i=0;i<bills.length;i++)if(counts[i]!=null)total+=(long)bills[i]*num(counts[i]);totalView.setText(String.format(java.util.Locale.US,"TOTAL: $%,d",total));}
    private void showSummary(){StringBuilder s=new StringBuilder("RESUMEN DEL CUADRE\n\nBILLETES\n");long total=0;for(int i=0;i<bills.length;i++){int n=num(counts[i]);s.append("$").append(bills[i]).append(" × ").append(n).append(" = $").append((long)bills[i]*n).append("\n");total+=(long)bills[i]*n;}s.append("\nTOTAL: $").append(total).append("\n\nINVENTARIO\n");for(int i=0;i<products.size();i++){EditText[] p=products.get(i);s.append("Producto ").append(i+1).append(": D1 disponible ").append(Math.max(0,num(p[0])-num(p[1]))).append(", D2 final ").append(Math.max(0,num(p[2])-num(p[3]))).append("\n");}new AlertDialog.Builder(this).setTitle("Resumen").setMessage(s.toString()).setPositiveButton("Cerrar",null).show();}
}

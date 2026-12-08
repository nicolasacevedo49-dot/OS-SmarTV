package ar.tv.andes;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Inicio extends Activity {
    private final Map<String,String> apps = new LinkedHashMap<>();
    private final List<String> favorites = new ArrayList<>();
    private final String[] themes = {"Cordillera", "Bosque", "Noche"};
    private final int[][] colors = {{0xff462039,0xff151423,0xffffbb82},{0xff154d49,0xff0e2025,0xff89e5c0},{0xff233954,0xff101626,0xff9fc7ff}};
    private LinearLayout root, grid, row;
    private int theme, columns, tileCount;
    private boolean compact;
    private android.content.SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("inicio", MODE_PRIVATE);
        theme = prefs.getInt("tema", 0);
        compact = prefs.getBoolean("compacta", false);
        String saved = prefs.getString("favoritos","com.google.android.youtube.tv,com.spotify.tv.android,@tv,@hdmi");
        if (!saved.isEmpty()) favorites.addAll(Arrays.asList(saved.split(",")));
    }
    @Override public void onResume() {
        super.onResume();
        apps.clear();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
            for (ResolveInfo info : getPackageManager().queryIntentActivities(query,0)) {
                String pkg = info.activityInfo.packageName;
                if (!pkg.equals(getPackageName())) apps.put(pkg,info.loadLabel(getPackageManager()).toString());
            }
        }
        apps.put("@tv","TV en vivo");
        apps.put("@hdmi","Entradas HDMI");
        render();
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private void title(String name,int size) {
        TextView text = new TextView(this);
        text.setText(name);
        text.setTextColor(Color.WHITE);
        text.setTextSize(size);
        root.addView(text);
    }
    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{colors[theme][0],colors[theme][1]}));
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(36),dp(24),dp(36),dp(24));
        scroll.addView(root);
        setContentView(scroll);
        title("Mi TV",38);
        title("Favoritos",20);
        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        root.addView(grid);
        columns = compact ? 5 : 4;
        tileCount = 0;
        for (String pkg : favorites) {
            if (!apps.containsKey(pkg)) continue;
            if (tileCount++ % columns == 0) {
                row = new LinearLayout(this);
                grid.addView(row);
            }
            Button tile = button(apps.get(pkg),() -> launch(pkg));
            int width = (getResources().getDisplayMetrics().widthPixels - dp(72)) / columns - dp(8);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width,dp(compact ? 62 : 86));
            lp.setMargins(dp(4),dp(6),dp(4),dp(6));
            row.addView(tile,lp);
        }
        LinearLayout controls = new LinearLayout(this);
        root.addView(controls);
        controls.addView(button("Aplicaciones",() -> choose(false)));
        controls.addView(button("Personalizar",this::settings));
        controls.addView(button("Ajustes de TV",() -> open(new Intent(android.provider.Settings.ACTION_SETTINGS))));
        scroll.requestFocus(View.FOCUS_DOWN);
    }
    private Button button(String name,Runnable action) {
        Button b = new Button(this);
        b.setText(name);
        b.setAllCaps(false);
        b.setFocusable(true);
        b.setTextSize(compact ? 16 : 18);
        b.setOnFocusChangeListener((v,focused) -> paint(b,focused));
        paint(b,false);
        b.setOnClickListener(v -> action.run());
        return b;
    }
    private void paint(Button b,boolean focus) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(focus ? colors[theme][2] : 0xff292b39);
        b.setTextColor(focus ? 0xff141520 : Color.WHITE);
        b.setBackground(bg);
    }
    private void open(Intent intent) {
        try {
            if (intent != null) { startActivity(intent); return; }
        } catch (ActivityNotFoundException | SecurityException ignored) {}
        Toast.makeText(this,"Esta opción no está disponible en el televisor",Toast.LENGTH_SHORT).show();
    }
    private void launch(String pkg) {
        if (pkg.equals("@hdmi")) { open(new Intent("com.android.tv.action.VIEW_INPUTS")); return; }
        if (pkg.equals("@tv")) { open(new Intent().setClassName("com.tcl.tv","com.tcl.tv.TVActivity")); return; }
        Intent intent = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        open(intent != null ? intent : getPackageManager().getLaunchIntentForPackage(pkg));
    }
    private void menu(String title,String[] items,java.util.function.IntConsumer select) {
        new AlertDialog.Builder(this).setTitle(title).setItems(items,(d,i)->select.accept(i)).show();
    }
    private void settings() {
        menu("Personalizar inicio",new String[]{"Agregar o quitar favoritos","Ordenar favoritos","Tema: "+themes[theme],"Vista compacta: "+(compact?"sí":"no")},i->{
            if (i==0) choose(true);
            if (i==1) reorder();
            if (i==2) menu("Elegí un tema",themes,n->{theme=n; prefs.edit().putInt("tema",n).apply(); render();});
            if (i==3) { compact=!compact; prefs.edit().putBoolean("compacta",compact).apply(); render(); }
        });
    }
    private void save() {
        prefs.edit().putString("favoritos",android.text.TextUtils.join(",",favorites)).apply();
        render();
    }
    private void choose(boolean edit) {
        List<String> ids = new ArrayList<>(apps.keySet());
        ids.sort((a,b)->apps.get(a).compareToIgnoreCase(apps.get(b)));
        String[] names = new String[ids.size()];
        for(int i=0;i<ids.size();i++) names[i]=(edit && favorites.contains(ids.get(i))?"✓  ":"")+apps.get(ids.get(i));
        menu(edit?"Elegí un favorito":"Aplicaciones",names,i->{
            String id=ids.get(i);
            if (!edit) {launch(id);return;}
            if (!favorites.remove(id)) favorites.add(id);
            save();
        });
    }
    private void reorder() {
        List<String> visible = new ArrayList<>();
        for(String id:favorites) if(apps.containsKey(id)) visible.add(id);
        if(visible.size()<2) {Toast.makeText(this,"Agregá al menos dos favoritos",Toast.LENGTH_SHORT).show();return;}
        String[] labels=new String[visible.size()];
        for(int i=0;i<labels.length;i++) labels[i]=apps.get(visible.get(i));
        menu("Elegí qué mover",labels,i->menu("Elegí su nueva posición",labels,j->{
            String id=visible.remove(i);
            visible.add(j,id);
            favorites.removeAll(visible);
            favorites.addAll(0,visible);
            save();
        }));
    }
}

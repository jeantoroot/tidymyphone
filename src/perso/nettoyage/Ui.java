package perso.nettoyage;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Petits éléments communs aux écrans. */
final class Ui {
    private Ui() {}
    static final Handler ECRAN = new Handler(Looper.getMainLooper());
    static final ExecutorService FOND = Executors.newSingleThreadExecutor();
    private static final ExecutorService ICONES = Executors.newFixedThreadPool(2);
    private static final LruCache<String, Drawable.ConstantState> MEMOIRE = new LruCache<>(150);

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static LinearLayout colonne(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }

    static LinearLayout racine(Activity a) {
        LinearLayout l = colonne(a); l.setBackgroundColor(a.getColor(R.color.fond));
        l.setOnApplyWindowInsetsListener((v, w) -> {
            android.graphics.Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime() | WindowInsets.Type.displayCutout());
            v.setPadding(i.left, i.top, i.right, i.bottom); return WindowInsets.CONSUMED;
        });
        return l;
    }

    static TextView texte(Context c, String s, float taille, int couleur) { TextView t = new TextView(c); t.setText(s); t.setTextSize(taille); t.setTextColor(c.getColor(couleur)); return t; }

    static TextView titre(Context c, String s) {
        TextView t = texte(c, s, 26, R.color.texte); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); t.setPadding(dp(c, 24), dp(c, 24), dp(c, 24), dp(c, 12)); t.setAccessibilityHeading(true); return t;
    }

    /** Titre d'onglet, avec « ? » à droite. */
    static View entete(Activity a, String s) {
        LinearLayout l = new LinearLayout(a); l.setGravity(Gravity.CENTER_VERTICAL); l.addView(titre(a, s), new LinearLayout.LayoutParams(0, -2, 1)); ImageView i = new ImageView(a); i.setImageResource(R.drawable.ic_aide); i.setColorFilter(a.getColor(R.color.accent)); int p = dp(a, 12); i.setPadding(p, p, p, p);
        i.setContentDescription("Aide"); i.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), null, forme(a, R.color.carte, 24))); i.setOnClickListener(v -> a.startActivity(new android.content.Intent(a, Aide.class)));
        LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(dp(a, 48), dp(a, 48)); q.setMarginEnd(dp(a, 16)); q.topMargin = dp(a, 8); l.addView(i, q); return l;
    }

    static GradientDrawable forme(Context c, int couleur, int rayon) { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(c, rayon)); g.setColor(c.getColor(couleur)); return g; }

    static LinearLayout carte(Context c) {
        LinearLayout l = colonne(c); l.setBackground(forme(c, R.color.carte, 24)); l.setClipToOutline(true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(dp(c, 16), 0, dp(c, 16), dp(c, 12)); l.setLayoutParams(p); return l;
    }

    static Button bouton(Context c, String s, boolean fort, Runnable r) {
        Button b = new Button(c, null, 0, android.R.style.Widget_Material_Button_Borderless);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16); b.setSingleLine(false); b.setMinHeight(dp(c, 52)); b.setPadding(dp(c, 20), dp(c, 8), dp(c, 20), dp(c, 8)); b.setStateListAnimator(null);
        int plein = c.getColor(fort ? R.color.accent : R.color.fond), t = c.getColor(fort ? R.color.sur_accent : R.color.accent);
        GradientDrawable g = forme(c, fort ? R.color.accent : R.color.fond, 26); g.setColor(new ColorStateList(new int[][] {{-android.R.attr.state_enabled}, {}}, new int[] {c.getColor(R.color.trait), plein}));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), g, null));
        b.setTextColor(new ColorStateList(new int[][] {{-android.R.attr.state_enabled}, {}}, new int[] {c.getColor(R.color.discret), t}));
        b.setOnClickListener(v -> r.run()); return b;
    }

    /** Ligne touchable : titre, détail, et un élément à droite s'il y en a un. */
    static final class Ligne extends LinearLayout {
        final ImageView icone; final TextView titre, detail; final LinearLayout textes;
        Ligne(Context c, View droite) {
            super(c); setGravity(Gravity.CENTER_VERTICAL); setMinimumHeight(dp(c, 68)); setPadding(dp(c, 20), dp(c, 12), dp(c, 16), dp(c, 12));
            icone = new ImageView(c); icone.setVisibility(GONE); LayoutParams i = new LayoutParams(dp(c, 40), dp(c, 40)); i.setMarginEnd(dp(c, 14)); addView(icone, i);
            textes = colonne(c); titre = texte(c, "", 16, R.color.texte); detail = texte(c, "", 14, R.color.discret); detail.setPadding(0, dp(c, 2), 0, 0); textes.addView(titre); textes.addView(detail);
            addView(textes, new LayoutParams(0, -2, 1));
            if (droite != null) { LayoutParams p = new LayoutParams(-2, -2); p.setMarginStart(dp(c, 12)); addView(droite, p); }
        }
        Ligne dire(String t, String d) { titre.setText(t); detail.setText(d); detail.setVisibility(d == null || d.isEmpty() ? GONE : VISIBLE); return this; }
        /** Pastille de couleur avec une icône blanche. */
        Ligne badge(int image, int couleur) {
            icone.setImageResource(image); icone.setColorFilter(getContext().getColor(R.color.blanc)); icone.setBackground(forme(getContext(), couleur, 20)); int p = dp(getContext(), 10); icone.setPadding(p, p, p, p);
            icone.setVisibility(VISIBLE); return this;
        }
        Ligne action(Runnable r) { touchable(this); setOnClickListener(v -> r.run()); return this; }
    }

    static void touchable(View v) { v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22808080), null, new android.graphics.drawable.ColorDrawable(-1))); }

    static TextView chevron(Context c) { TextView t = texte(c, "›", 24, R.color.discret); t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return t; }

    static View trait(Context c) { View v = new View(c); v.setBackgroundColor(c.getColor(R.color.trait)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, 0.7f))); p.setMargins(dp(c, 20), 0, dp(c, 20), 0); v.setLayoutParams(p); return v; }

    /** Bandeau coloré en haut d'un écran. */
    static LinearLayout bandeau(Context c) {
        LinearLayout l = carte(c); l.setBackground(degrade(c, R.color.haut_debut, R.color.haut_fin));
        l.setPadding(dp(c, 20), dp(c, 24), dp(c, 20), dp(c, 20)); l.setGravity(Gravity.CENTER_HORIZONTAL); return l;
    }
    static GradientDrawable degrade(Context c, int a, int b) { GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {c.getColor(a), c.getColor(b)}); g.setCornerRadius(dp(c, 28)); return g; }
    static TextView centre(Context c, String s, float taille, int couleur) { TextView t = texte(c, s, taille, couleur); t.setGravity(Gravity.CENTER); return t; }
    static TextView gros(Context c, String s, float taille) { TextView t = centre(c, s, taille, R.color.blanc); t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return t; }

    /** Bouton posé sur le bandeau : blanc plein, ou transparent. */
    static Button boutonClair(Context c, String s, boolean plein, Runnable r) {
        Button b = bouton(c, s, plein, r); GradientDrawable g = forme(c, R.color.blanc, 26); int[][] e = {{-android.R.attr.state_enabled}, {}};
        g.setColor(new ColorStateList(e, new int[] {0x26FFFFFF, plein ? c.getColor(R.color.blanc) : 0})); b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), g, forme(c, R.color.blanc, 26)));
        b.setTextColor(new ColorStateList(e, new int[] {c.getColor(R.color.blanc_doux), c.getColor(plein ? R.color.haut_fin : R.color.blanc)})); return b;
    }

    /** Écran simple : fond, défilement, et la colonne à remplir. */
    static LinearLayout page(Activity a) { LinearLayout r = racine(a), l = colonne(a); r.addView(defilant(a, l), new LinearLayout.LayoutParams(-1, -1)); a.setContentView(r); return l; }
    static android.widget.ScrollView defilant(Context c, LinearLayout l) { android.widget.ScrollView s = new android.widget.ScrollView(c); l.setPadding(0, 0, 0, dp(c, 16)); s.addView(l); return s; }
    static void section(Context c, LinearLayout l, String s) { TextView t = texte(c, s, 17, R.color.texte); t.setPadding(dp(c, 24), dp(c, 8), dp(c, 24), dp(c, 8)); t.setAccessibilityHeading(true); l.addView(t); }
    static void note(Context c, LinearLayout l, String s) { TextView t = texte(c, s, 14, R.color.discret); t.setPadding(dp(c, 24), 0, dp(c, 24), dp(c, 12)); l.addView(t); }

    static void icone(ImageView v, String paquet) {
        v.setVisibility(View.VISIBLE); v.setTag(paquet); Drawable.ConstantState s = MEMOIRE.get(paquet);
        if (s != null) { v.setImageDrawable(s.newDrawable(v.getResources())); return; }
        v.setImageDrawable(null); Context c = v.getContext().getApplicationContext();
        ICONES.execute(() -> {
            if (!paquet.equals(v.getTag())) return;
            Drawable d; try { d = c.getPackageManager().getApplicationIcon(paquet); } catch (Exception e) { d = c.getPackageManager().getDefaultActivityIcon(); }
            Drawable x = d; ECRAN.post(() -> { if (x.getConstantState() != null) MEMOIRE.put(paquet, x.getConstantState()); if (paquet.equals(v.getTag())) v.setImageDrawable(x); });
        });
    }

    static boolean vivante(Activity a) { return !a.isFinishing() && !a.isDestroyed(); }
    static void dire(Activity a, String titre, String m) { if (vivante(a)) new AlertDialog.Builder(a).setTitle(titre).setMessage(m).setPositiveButton("OK", null).show(); }
    static String nombre(int n, String un, String plusieurs) { return n + " " + (n > 1 ? plusieurs : un); }
    static String majuscule(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
    static android.widget.Switch teinter(android.widget.Switch s) {
        int[][] e = {{android.R.attr.state_checked}, {}}; Context c = s.getContext(); s.setThumbTintList(new ColorStateList(e, new int[] {c.getColor(R.color.accent), 0xFFB0BCBF})); s.setTrackTintList(new ColorStateList(e, new int[] {c.getColor(R.color.accent) & 0x66FFFFFF, 0x66808C90})); return s;
    }
    static String date(long t) { return new java.text.SimpleDateFormat("EEEE d MMMM 'à' H'\u00a0h\u00a0'mm", java.util.Locale.FRENCH).format(new java.util.Date(t)); }
    static void vider(ViewGroup g) { g.removeAllViews(); }
}

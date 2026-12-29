package perso.nettoyage;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Toutes les applis, la plus gourmande en premier, avec un interrupteur pour la nettoyer ou l'ignorer. */
public class Applis extends Activity {
    private static final class Une { String paquet, nom, cherche; long cache; boolean partage; }
    private final List<Une> toutes = new ArrayList<>(), vues = new ArrayList<>(); private Reglages reg; private Liste liste; private EditText champ; private TextView vide;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); reg = new Reglages(this); LinearLayout l = Ui.racine(this); l.addView(Ui.titre(this, "Applis à nettoyer"));
        TextView t = Ui.texte(this, "Interrupteur éteint : l'appli est ignorée, son cache n'est pas touché. Toucher une ligne pour en savoir plus.", 14, R.color.discret); t.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), Ui.dp(this, 12)); l.addView(t);
        champ = new EditText(this); champ.setHint("Chercher une appli"); champ.setSingleLine(); champ.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); champ.setTextSize(16); champ.setTextColor(getColor(R.color.texte)); champ.setHintTextColor(getColor(R.color.discret));
        champ.setBackground(Ui.forme(this, R.color.carte, 24)); champ.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Ui.dp(this, 50)); p.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 8)); l.addView(champ, p);
        champ.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {} @Override public void onTextChanged(CharSequence s, int a, int c, int d) {} @Override public void afterTextChanged(Editable e) { filtrer(); } });
        ListView v = new ListView(this); v.setDivider(null); v.setAdapter(liste = new Liste()); v.setOnItemClickListener((x, y, i, z) -> Appli.ouvrir(this, vues.get(i).paquet));
        vide = Ui.texte(this, "Chargement", 15, R.color.discret); vide.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), 0); l.addView(vide); v.setEmptyView(vide); l.addView(v, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(l);
        Moteur.Analyse a = Accueil.analyse;
        Ui.FOND.execute(() -> { List<Une> u = charger(a); Ui.ECRAN.post(() -> { if (Ui.vivante(this)) { toutes.addAll(u); filtrer(); } }); });
    }

    @Override protected void onResume() { super.onResume(); if (liste != null) liste.notifyDataSetChanged(); }

    private List<Une> charger(Moteur.Analyse a) {
        Map<String, Long> taille = new HashMap<>(); Map<String, Boolean> partage = new HashMap<>();
        if (a != null) for (Calcul.Cache c : a.caches) for (String s : c.paquets) { taille.merge(s, c.taille, Math::max); partage.put(s, c.paquets.size() > 1); }
        PackageManager pm = getPackageManager(); List<Une> l = new ArrayList<>();
        for (ApplicationInfo i : pm.getInstalledApplications(0)) {
            Une u = new Une(); u.paquet = i.packageName; u.cache = taille.getOrDefault(u.paquet, 0L); u.partage = partage.getOrDefault(u.paquet, false);
            // Composants internes sans icône et presque sans cache : du bruit dans la liste
            boolean choisie = reg.ignorees().contains(u.paquet) || reg.autorisees().contains(u.paquet);
            if (!choisie && u.cache < 5 * Calcul.MO && pm.getLaunchIntentForPackage(u.paquet) == null) continue;
            u.nom = pm.getApplicationLabel(i).toString(); u.cherche = simple(u.nom + " " + u.paquet); l.add(u);
        }
        l.sort((x, y) -> x.cache != y.cache ? Long.compare(y.cache, x.cache) : x.nom.compareToIgnoreCase(y.nom)); return l;
    }

    private static String simple(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.FRENCH); }

    private void filtrer() { String q = simple(champ.getText().toString().trim()); vues.clear(); for (Une u : toutes) if (u.cherche.contains(q)) vues.add(u); vide.setText("Aucune appli trouvée"); liste.notifyDataSetChanged(); }

    private String detailCourt(Une u) {
        String m = reg.protection(u.paquet); boolean i = reg.ignoree(u.paquet);
        return Calcul.taille(u.cache) + (i ? m == null ? " · ignorée" : " · protégée d'office : " + m : m == null ? "" : " · protection retirée à la main");
    }

    private final class Liste extends BaseAdapter {
        @Override public int getCount() { return vues.size(); }
        @Override public Object getItem(int i) { return vues.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup g) {
            Ui.Ligne l; Switch s;
            if (v == null) { s = Ui.teinter(new Switch(Applis.this)); s.setFocusable(false); s.setMinHeight(Ui.dp(Applis.this, 48)); l = new Ui.Ligne(Applis.this, s); l.setTag(s); } else { l = (Ui.Ligne) v; s = (Switch) l.getTag(); }
            Une u = vues.get(i); l.dire(u.nom, detailCourt(u)); Ui.icone(l.icone, u.paquet);
            s.setOnCheckedChangeListener(null); s.setChecked(!reg.ignoree(u.paquet)); s.setContentDescription("Nettoyer " + u.nom);
            s.setOnCheckedChangeListener((x, oui) -> { reg.ignorer(u.paquet, !oui); l.dire(u.nom, detailCourt(u)); });
            return l;
        }
    }
}

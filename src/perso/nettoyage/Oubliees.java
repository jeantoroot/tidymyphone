package perso.nettoyage;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Applis archivées, et applis plus ouvertes depuis trois mois. Rien n'est désinstallé sans un appui sur l'appli, puis sur « Désinstaller ». */
public class Oubliees extends Activity {
    private static final class Une { String paquet, nom; long date, taille; boolean archivee; }
    private LinearLayout page; private Reglages reg; private boolean occupe;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); reg = new Reglages(this); page = Ui.page(this); attente("Quelques instants"); }
    @Override protected void onResume() { super.onResume(); if (!occupe) lire(); }      // au retour d'une appli ouverte pour la sauvegarder

    private void attente(String s) { Ui.vider(page); page.addView(Ui.titre(this, "Applis oubliées")); LinearLayout c = Ui.carte(this); c.addView(new Ui.Ligne(this, null).dire(s, "")); page.addView(c); }

    private void lire() {
        occupe = true; Context c = getApplicationContext();
        Ui.FOND.execute(() -> {
            List<Une> l = null; String e = ""; try { l = charger(c, reg); } catch (IOException | JSONException | RuntimeException x) { Log.w("Nettoyage", "applis oubliées", x); e = x.getMessage(); }
            List<Une> r = l; String s = e; Ui.ECRAN.post(() -> { occupe = false; if (!Ui.vivante(this)) return; if (r == null) attente("Lecture impossible. " + s); else montrer(r); });
        });
    }

    private static List<Une> charger(Context c, Reglages reg) throws IOException, JSONException {
        PackageManager pm = c.getPackageManager(); List<Une> l = new ArrayList<>(); List<Integer> uids = new ArrayList<>(); JSONArray demande = new JSONArray(); long m = System.currentTimeMillis();
        List<PackageInfo> tous = Build.VERSION.SDK_INT >= 35 ? pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.MATCH_ARCHIVED_PACKAGES)) : pm.getInstalledPackages(0);
        JSONObject u = new JSONObject(Pont.appeler(c, INettoyeur::usage)); JSONObject vues = u.getJSONObject("vues"); Set<String> actives = new HashSet<>(reg.roles()); JSONArray w = u.getJSONArray("widgets"); for (int i = 0; i < w.length(); i++) actives.add(w.getString(i));
        String n = android.provider.Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners"); if (n != null) for (String s : n.split(":")) actives.add(s.split("/")[0]);
        List<android.content.ComponentName> admins = c.getSystemService(android.app.admin.DevicePolicyManager.class).getActiveAdmins(); if (admins != null) for (android.content.ComponentName a : admins) actives.add(a.getPackageName());
        for (PackageInfo i : tous) {
            ApplicationInfo a = i.applicationInfo; if (a == null || (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || i.packageName.equals(c.getPackageName()) || i.packageName.equals(Pont.SHIZUKU)) continue;
            Une x = new Une(); x.paquet = i.packageName; x.archivee = Build.VERSION.SDK_INT >= 35 && a.isArchived;
            // Sans icône à toucher, « pas ouverte » ne veut rien dire ; widget, clavier ou service en cours : elle sert
            if (!x.archivee && (pm.getLaunchIntentForPackage(x.paquet) == null || actives.contains(x.paquet) || reg.gardees().contains(x.paquet) || !Oubli.ancienne(vues.optLong(x.paquet), i.firstInstallTime, m))) continue;
            x.date = x.archivee ? i.getArchiveTimeMillis() : Oubli.repere(vues.optLong(x.paquet), i.firstInstallTime); x.nom = pm.getApplicationLabel(a).toString(); l.add(x); uids.add(a.uid); demande.put(a.uid);
        }
        JSONObject t = new JSONObject(Pont.appeler(c, k -> k.tailles(demande.toString()))); for (int i = 0; i < l.size(); i++) l.get(i).taille = t.optLong("" + uids.get(i));
        l.sort((x, y) -> Long.compare(y.taille, x.taille)); return l;
    }

    private void montrer(List<Une> l) {
        Ui.vider(page); page.addView(Ui.titre(this, "Applis oubliées")); Ui.note(this, page, "Touche une appli pour choisir. Rien n'est désinstallé sans ton accord, et le nettoyage automatique n'y touche jamais.");
        groupe("Archivées", "L'appli est partie, mais ses données prennent encore de la place. Android peut la remettre.", l, true);
        groupe("Pas ouvertes depuis " + Oubli.MOIS + " mois", "Une appli peut servir sans être ouverte, par exemple pour une montre ou un objet connecté. Celles qui ont un widget en place ne sont pas proposées.", l, false);
    }

    private void groupe(String titre, String note, List<Une> l, boolean archivees) {
        if (archivees && Build.VERSION.SDK_INT < 35) return; Ui.section(this, page, titre); Ui.note(this, page, note); LinearLayout c = Ui.carte(this); page.addView(c); long m = System.currentTimeMillis();
        for (Une u : l) if (u.archivee == archivees) {
            if (c.getChildCount() > 0) c.addView(Ui.trait(this)); String p = reg.protection(u.paquet);
            Ui.Ligne i = new Ui.Ligne(this, Ui.chevron(this)).dire(u.nom, (u.taille > 0 ? Calcul.taille(u.taille) + " · " : "") + Oubli.phrase(archivees, u.date, m) + (p == null ? "" : "\nAppli sensible : " + p)).action(() -> choisir(u)); Ui.icone(i.icone, u.paquet); c.addView(i);
        }
        if (c.getChildCount() == 0) c.addView(new Ui.Ligne(this, null).dire("Aucune", ""));
    }

    private void choisir(Une u) {
        if (occupe) return; LinearLayout v = Ui.colonne(this); int p = Ui.dp(this, 24); TextView t = Ui.texte(this, Oubli.conseil(reg.protection(u.paquet), u.archivee), 15, R.color.texte); t.setPadding(0, 0, 0, Ui.dp(this, 16)); v.addView(t);
        android.view.View z = Ui.defilant(this, v); v.setPadding(p, Ui.dp(this, 12), p, 0); AlertDialog d = new AlertDialog.Builder(this).setTitle(u.nom).setView(z).setNegativeButton("Annuler", null).create();
        if (u.archivee) bouton(v, d, "Remettre l'appli", () -> faire(u, false)); else bouton(v, d, "Ouvrir l'appli", () -> { Intent i = getPackageManager().getLaunchIntentForPackage(u.paquet); if (i != null) startActivity(i); });
        bouton(v, d, "Désinstaller" + (u.taille > 0 ? " (" + Calcul.taille(u.taille) + ")" : ""), () -> faire(u, true)); if (!u.archivee) bouton(v, d, "Garder, ne plus proposer", () -> { reg.garderAppli(u.paquet); lire(); }); d.show();
    }
    private void bouton(LinearLayout v, AlertDialog d, String s, Runnable r) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.bottomMargin = Ui.dp(this, 8); v.addView(Ui.bouton(this, s, s.startsWith("Désinstaller"), () -> { d.dismiss(); r.run(); }), p); }

    private void faire(Une u, boolean retirer) {
        occupe = true; attente(retirer ? "Désinstallation de " + u.nom : "Demande au Play Store"); Context c = getApplicationContext();
        Ui.FOND.execute(() -> {
            String e; try { e = Pont.appeler(c, n -> retirer ? n.desinstaller(u.paquet) : n.retablir(u.paquet)); } catch (IOException x) { e = x.getMessage(); }
            if (retirer && e.isEmpty()) try { reg.passage(new JSONObject().put("date", System.currentTimeMillis()).put("dechets", u.taille).put("reussi", true).put("effaces", new JSONArray().put(new JSONObject().put("nom", u.nom).put("quoi", "Appli désinstallée").put("taille", u.taille))), false); } catch (JSONException x) { throw new IllegalStateException(x); }
            String s = e; Ui.ECRAN.post(() -> { occupe = false; Accueil.analyse = null; if (!Ui.vivante(this)) return; Ui.dire(this, u.nom, !s.isEmpty() ? "Ça n'a pas marché. " + s : retirer ? "Désinstallée, données comprises." : "Le Play Store la télécharge. Elle reviendra dans quelques instants, avec ses données."); lire(); });
        });
    }
}

package perso.nettoyage;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/** Grand cercle de l'accueil : place occupée sur le téléphone, ou un arc qui tourne pendant le travail. */
final class Anneau extends View {
    private final Paint fond = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG); private float part, but = -1, angle; private boolean tourne; private ValueAnimator anime;

    Anneau(Context c) {
        super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (Paint p : new Paint[] {fond, arc}) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Ui.dp(c, 12)); p.setStrokeCap(Paint.Cap.ROUND); } fond.setColor(0x33FFFFFF); arc.setColor(c.getColor(R.color.rayon));
    }

    void montrer(float p) { if (!tourne && p == but) return; arreter(); tourne = false; but = p; anime = ValueAnimator.ofFloat(part, p); anime.setDuration(900); anime.setInterpolator(new DecelerateInterpolator()); anime.addUpdateListener(a -> { part = (float) a.getAnimatedValue(); invalidate(); }); anime.start(); }
    void tourner() { if (tourne) return; arreter(); tourne = true; anime = ValueAnimator.ofFloat(0, 360); anime.setDuration(1400); anime.setRepeatCount(ValueAnimator.INFINITE); anime.setInterpolator(new LinearInterpolator()); anime.addUpdateListener(a -> { angle = (float) a.getAnimatedValue(); invalidate(); }); anime.start(); }
    private void arreter() { if (anime != null) anime.cancel(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); arreter(); }

    @Override protected void onDraw(Canvas c) {
        float m = fond.getStrokeWidth() / 2 + 1, w = getWidth() - m, h = getHeight() - m; c.drawArc(m, m, w, h, 0, 360, false, fond);
        if (tourne) c.drawArc(m, m, w, h, angle - 90, 80, false, arc); else if (part > 0) c.drawArc(m, m, w, h, -90, 360 * part, false, arc);
    }
}

package com.gestionnaire.gestion;

import java.awt.*;
import java.awt.image.BufferedImage;

/** Icône de l'application (sans dépendance : utilisée aussi pour fabriquer le .ico de l'installateur). */
public final class Icone {

    private Icone() {}

    /** Icône dessinée : toque de diplômé blanche sur fond indigo. */
    public static BufferedImage image(int taille) {
        BufferedImage img = new BufferedImage(taille, taille, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x4F46E5));
        int r = Math.max(4, taille / 5);
        g.fillRoundRect(0, 0, taille, taille, r, r);
        g.setColor(Color.WHITE);
        double s = taille / 32.0;
        Polygon plateau = new Polygon(
                new int[]{(int) (16 * s), (int) (29 * s), (int) (16 * s), (int) (3 * s)},
                new int[]{(int) (7 * s), (int) (13 * s), (int) (19 * s), (int) (13 * s)}, 4);
        g.fillPolygon(plateau);
        g.fillRoundRect((int) (9 * s), (int) (15 * s), (int) (14 * s), (int) (8 * s), (int) (4 * s), (int) (4 * s));
        g.setStroke(new BasicStroke((float) Math.max(1, 1.5 * s)));
        g.drawLine((int) (26 * s), (int) (14 * s), (int) (26 * s), (int) (22 * s));
        g.fillOval((int) (24.5 * s), (int) (21 * s), (int) (3 * s), (int) (3 * s));
        g.dispose();
        return img;
    }
}

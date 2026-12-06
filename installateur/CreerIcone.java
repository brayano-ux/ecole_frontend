import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** Génère l'icône .ico de l'installateur à partir du dessin du lanceur (Icone.image). Usage : CreerIcone <sortie.ico> */
public class CreerIcone {
    public static void main(String[] a) throws Exception {
        int[] tailles = {16, 24, 32, 48, 64, 128, 256};
        List<byte[]> pngs = new ArrayList<>();
        for (int t : tailles) {
            BufferedImage img = (BufferedImage) Class.forName("com.gestionnaire.gestion.Icone")
                    .getDeclaredMethod("image", int.class).invoke(null, t);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            pngs.add(out.toByteArray());
        }
        ByteBuffer en = ByteBuffer.allocate(6 + 16 * tailles.length).order(ByteOrder.LITTLE_ENDIAN);
        en.putShort((short) 0).putShort((short) 1).putShort((short) tailles.length);
        int decalage = 6 + 16 * tailles.length;
        for (int i = 0; i < tailles.length; i++) {
            int t = tailles[i];
            en.put((byte) (t >= 256 ? 0 : t)).put((byte) (t >= 256 ? 0 : t)).put((byte) 0).put((byte) 0)
              .putShort((short) 1).putShort((short) 32).putInt(pngs.get(i).length).putInt(decalage);
            decalage += pngs.get(i).length;
        }
        try (FileOutputStream f = new FileOutputStream(a[0])) {
            f.write(en.array());
            for (byte[] p : pngs) f.write(p);
        }
    }
}

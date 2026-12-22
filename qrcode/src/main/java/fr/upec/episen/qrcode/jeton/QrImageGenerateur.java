package fr.upec.episen.qrcode.jeton;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Map;

/** Draws a QR code (ZXing) and returns it as a base64-encoded PNG. */
@Component
public class QrImageGenerateur {

    private final QRCodeWriter writer = new QRCodeWriter();

    public String pngBase64(String contenu, int taille) {
        try {
            BitMatrix matrice = writer.encode(contenu, BarcodeFormat.QR_CODE, taille, taille,
                    Map.of(EncodeHintType.MARGIN, 2));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrice, "PNG", png);
            return Base64.getEncoder().encodeToString(png.toByteArray());
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("QR-code image generation failed", e);
        }
    }
}

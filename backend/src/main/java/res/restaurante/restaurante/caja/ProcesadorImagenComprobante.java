package res.restaurante.restaurante.caja;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;


final class ProcesadorImagenComprobante {
    private ProcesadorImagenComprobante() {}

    private static final long MAX_PIXELS = 25_000_000L;

    static BufferedImage decodificar(byte[] data) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            if (in == null) throw new IOException();
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException();
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("jpg") && !format.equals("png")) throw new IOException();
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w < 1 || h < 1 || (long) w * h > MAX_PIXELS) throw new IOException();
                BufferedImage decoded = reader.read(0);
                if (decoded == null) throw new IOException();
                if (decoded.getColorModel().hasAlpha()) {
                    BufferedImage rgb = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = rgb.createGraphics();
                    g.drawImage(decoded, 0, 0, java.awt.Color.WHITE, null);
                    g.dispose();
                    return rgb;
                }
                return decoded;
            } finally {
                reader.dispose();
            }
        }
    }

    static byte[] codificarWebp(BufferedImage image) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByMIMEType("image/webp");
        if (!writers.hasNext())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "El servidor no tiene encoder WebP configurado");
        ImageWriter writer = writers.next();
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream(); ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            ImageWriteParam params = writer.getDefaultWriteParam();
            if (params.canWriteCompressed()) {
                params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                String[] types = params.getCompressionTypes();
                if (types != null && types.length > 0) {
                    String lossy = java.util.Arrays.stream(types)
                            .filter(type -> type.equalsIgnoreCase("Lossy"))
                            .findFirst().orElse(types[0]);
                    params.setCompressionType(lossy);
                }
                params.setCompressionQuality(0.88f);
            }
            writer.write(null, new javax.imageio.IIOImage(image, null, null), params);
            out.flush();
            return bytes.toByteArray();
        } finally {
            writer.dispose();
        }
    }
}

package res.restaurante.restaurante.caja;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.caja.entidad.ComprobanteGasto;
import res.restaurante.restaurante.caja.repositorio.ComprobanteGastoRepository;
import res.restaurante.restaurante.caja.repositorio.GastoRepository;
import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.caja.CajaDto.Comprobante;

@Service
public class ComprobanteGastoService {
    private static final long MAX_BYTES = 10L * 1024 * 1024, MAX_PIXELS = 25_000_000L;
    private final AccesoService acceso;
    private final SucursalRepository sucursales;
    private final GastoRepository gastos;
    private final ComprobanteGastoRepository comprobantes;

    public ComprobanteGastoService(AccesoService acceso, SucursalRepository sucursales, GastoRepository gastos, ComprobanteGastoRepository comprobantes) {
        this.acceso = acceso;
        this.sucursales = sucursales;
        this.gastos = gastos;
        this.comprobantes = comprobantes;
    }

    @Transactional
    public List<Comprobante> guardar(JwtUser actor, Long branch, Long expense, List<MultipartFile> files) {
        autorizar(actor, branch, "gastos.registrar");
        var gasto = gastos.bloquear(expense, branch).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Gasto inexistente"));
        validarCantidadArchivos(files == null ? 0 : files.size());
        if (comprobantes.countByIdGasto(expense) + files.size() > 3)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El gasto admite hasta tres comprobantes");
        List<Comprobante> out = new ArrayList<>();
        for (MultipartFile f : files) {
            if (f == null || f.isEmpty() || f.getSize() > MAX_BYTES)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cada comprobante debe pesar entre 1 byte y 10 MB");
            try {
                byte[] source = f.getBytes();
                BufferedImage image = decode(source);
                byte[] webp = encode(image);
                if (webp.length > MAX_BYTES) throw new IOException("El WebP excede 10 MB");
                ComprobanteGasto saved = comprobantes.saveAndFlush(new ComprobanteGasto(expense, webp));
                out.add(new Comprobante(saved.getIdComprobanteGasto(), "image/webp", saved.getTamanoBytes(), saved.getClaveAlmacenamiento()));
            } catch (IOException | RuntimeException e) {
                if (e instanceof ResponseStatusException r) throw r;
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo validar o convertir la imagen a WebP");
            }
        }
        return List.copyOf(out);
    }

    private BufferedImage decode(byte[] data) throws IOException {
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

    private byte[] encode(BufferedImage image) throws IOException {
        return codificarWebp(image);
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

    private void autorizar(JwtUser actor, Long branch, String permission) {
        sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal inexistente o inactiva"));
        if (!acceso.permisos(actor.userId(), branch).contains(permission))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permiso insuficiente");
    }

    static void validarCantidadArchivos(int count) {
        if (count < 1 || count > 3)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adjunta entre una y tres imágenes");
    }
}

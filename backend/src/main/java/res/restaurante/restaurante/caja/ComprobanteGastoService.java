package res.restaurante.restaurante.caja;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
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
    private static final long MAX_BYTES = 10L * 1024 * 1024;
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
    public List<Comprobante> guardar(JwtUser actor, Long branch, Long expense, List<ArchivoEntrada> files) {
        autorizar(actor, branch, "gastos.registrar");
        var gasto = gastos.bloquear(expense, branch).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Gasto inexistente"));
        validarCantidadArchivos(files == null ? 0 : files.size());
        if (comprobantes.countByIdGasto(expense) + files.size() > 3)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El gasto admite hasta tres comprobantes");
        List<Comprobante> out = new ArrayList<>();
        for (ArchivoEntrada f : files) {
            if (f == null || f.tamano() <= 0 || f.tamano() > MAX_BYTES)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cada comprobante debe pesar entre 1 byte y 10 MB");
            try {
                byte[] source = f.leer();
                BufferedImage image = ProcesadorImagenComprobante.decodificar(source);
                byte[] webp = ProcesadorImagenComprobante.codificarWebp(image);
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

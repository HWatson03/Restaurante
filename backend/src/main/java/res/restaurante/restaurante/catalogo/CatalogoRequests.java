package res.restaurante.restaurante.catalogo;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Solicitudes HTTP validadas para el módulo de catálogo, precios, equivalencias y recetas. */
public final class CatalogoRequests {
    private CatalogoRequests() { }

    public record CategoriaSolicitud(@NotBlank @Size(max = 100) String nombre, @Size(max = 240) String descripcion) {
        CatalogoDto.CategoriaSolicitud aDto() {
            return new CatalogoDto.CategoriaSolicitud(nombre, descripcion);
        }
    }

    public record ProveedorSolicitud(
            @NotBlank @Size(max = 140) String nombre,
            @Size(max = 160) String contacto,
            @Size(max = 40) String telefono,
            @Size(max = 500) String notas) {

        CatalogoDto.ProveedorSolicitud aDto() {
            return new CatalogoDto.ProveedorSolicitud(nombre, contacto, telefono, notas);
        }
    }

    public record UnidadSolicitud(
            @NotBlank @Size(max = 80) String nombre,
            @NotBlank @Size(max = 16) String simbolo,
            @NotBlank String tipo,
            @Min(0) @Max(6) int escala) {

        CatalogoDto.UnidadSolicitud aDto() {
            return new CatalogoDto.UnidadSolicitud(nombre, simbolo, tipo, escala);
        }
    }

    public record ProductoSolicitud(
            @NotNull @Positive Long idSucursal,
            Long idCategoriaMenu,
            Long idUnidadBase,
            @NotBlank @Size(max = 160) String nombre,
            @Size(max = 600) String descripcion,
            @NotBlank String tipo,
            boolean permiteDevolucion,
            boolean permiteReposicion,
            @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal precioSalon,
            @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal precioDelivery,
            @Size(max = 80) String icono) {

        CatalogoDto.ProductoSolicitud aDto() {
            return new CatalogoDto.ProductoSolicitud(
                    idSucursal, idCategoriaMenu, idUnidadBase, nombre, descripcion,
                    tipo, permiteDevolucion, permiteReposicion, icono);
        }
    }

    public record ProductoEdicion(
            Long idCategoriaMenu,
            Long idUnidadBase,
            @NotBlank @Size(max = 160) String nombre,
            @Size(max = 600) String descripcion,
            boolean permiteDevolucion,
            boolean permiteReposicion,
            @Size(max = 80) String icono) {

        CatalogoDto.ProductoEdicion aDto() {
            return new CatalogoDto.ProductoEdicion(
                    idCategoriaMenu, idUnidadBase, nombre, descripcion,
                    permiteDevolucion, permiteReposicion, icono);
        }
    }

    public record IconoProductoSolicitud(@Size(max = 80) String icono) { }

    public record VarianteSolicitud(@NotBlank @Size(max = 100) String nombre) {
        CatalogoDto.VarianteSolicitud aDto() {
            return new CatalogoDto.VarianteSolicitud(nombre);
        }
    }

    public record PrecioSolicitud(@NotBlank String canal, @NotNull @DecimalMin("0.00") BigDecimal importe) {
        CatalogoDto.PrecioSolicitud aDto() {
            return new CatalogoDto.PrecioSolicitud(canal, importe);
        }
    }

    public record DisponibilidadSolicitud(boolean agotado, @Size(max = 240) String motivo) {
        CatalogoDto.DisponibilidadSolicitud aDto() {
            return new CatalogoDto.DisponibilidadSolicitud(agotado, motivo);
        }
    }

    public record EquivalenciaSolicitud(
            @NotNull @Positive Long idUnidadPresentacion,
            @NotNull @DecimalMin("0.000001") BigDecimal factorBase,
            @Size(max = 160) String descripcion) {

        CatalogoDto.EquivalenciaSolicitud aDto() {
            return new CatalogoDto.EquivalenciaSolicitud(idUnidadPresentacion, factorBase, descripcion);
        }
    }

    public record ProveedorProductoSolicitud(
            @NotNull @Positive Long idProveedor,
            @Size(max = 100) String referencia) {

        CatalogoDto.ProveedorProductoSolicitud aDto() {
            return new CatalogoDto.ProveedorProductoSolicitud(idProveedor, referencia);
        }
    }

    public record RecetaSolicitud(
            Long idVarianteProducto,
            @Size(max = 2000) String instrucciones,
            @NotNull @Size(min = 1, max = 100) List<@Valid ComponenteSolicitud> componentes) {

        CatalogoDto.RecetaSolicitud aDto() {
            return new CatalogoDto.RecetaSolicitud(
                    idVarianteProducto,
                    instrucciones,
                    componentes.stream().map(c -> new CatalogoDto.ComponenteSolicitud(c.idProductoInsumo(), c.cantidad())).toList());
        }
    }

    public record ComponenteSolicitud(
            @NotNull @Positive Long idProductoInsumo,
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad) {
    }
}

package res.restaurante.restaurante.catalogo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class CatalogoDto {
    private CatalogoDto() { }
    public record Categoria(Long idCategoriaMenu, Long idSucursal, String nombre, String descripcion, boolean activa) { }
    public record CategoriaSolicitud(String nombre, String descripcion) { }
    public record ProveedorVista(Long idProveedor, Long idSucursal, String nombre, String contacto, String telefono,
                                 String notas, boolean activo) { }
    public record ProveedorSolicitud(String nombre, String contacto, String telefono, String notas) { }
    public record Unidad(Long idUnidadMedida, Long idSucursal, String nombre, String simbolo, String tipo, int escala,
                         boolean activa) { }
    public record UnidadSolicitud(String nombre, String simbolo, String tipo, int escala) { }
    public record Producto(Long idProducto, Long idSucursal, Long idCategoriaMenu, Long idUnidadBase, String nombre,
                           String descripcion, String tipo, boolean permiteDevolucion, boolean permiteReposicion,
                           boolean activo, boolean archivado, boolean agotado, List<Variante> variantes, String icono) { }
    public record ProductoSolicitud(Long idSucursal, Long idCategoriaMenu, Long idUnidadBase, String nombre,
                                    String descripcion, String tipo, boolean permiteDevolucion,
                                    boolean permiteReposicion, String icono) {
        public ProductoSolicitud(Long idSucursal, Long idCategoriaMenu, Long idUnidadBase, String nombre,
                                 String descripcion, String tipo, boolean permiteDevolucion, boolean permiteReposicion) {
            this(idSucursal, idCategoriaMenu, idUnidadBase, nombre, descripcion, tipo, permiteDevolucion, permiteReposicion, null);
        }
    }
    public record ProductoEdicion(Long idCategoriaMenu, Long idUnidadBase, String nombre, String descripcion,
                                  boolean permiteDevolucion, boolean permiteReposicion, String icono) {
        public ProductoEdicion(Long idCategoriaMenu, Long idUnidadBase, String nombre, String descripcion,
                               boolean permiteDevolucion, boolean permiteReposicion) {
            this(idCategoriaMenu, idUnidadBase, nombre, descripcion, permiteDevolucion, permiteReposicion, null);
        }
    }
    public record Variante(Long idVarianteProducto, Long idProducto, String nombre, boolean activa,
                           BigDecimal precioSalon, BigDecimal precioDelivery, boolean agotado) { }
    public record VarianteSolicitud(String nombre) { }
    public record PrecioSolicitud(String canal, BigDecimal importe) { }
    public record Precio(Long idPrecioVariante, String canal, BigDecimal importe, Instant vigenteDesde,
                         Instant vigenteHasta) { }
    public record Equivalencia(Long idEquivalenciaProducto, Long idProducto, Long idUnidadPresentacion,
                               String nombreUnidad, String simboloUnidad, BigDecimal factorBase,
                               String descripcion) { }
    public record EquivalenciaSolicitud(Long idUnidadPresentacion, BigDecimal factorBase, String descripcion) { }
    public record ProveedorProducto(Long idProveedor, String nombre, String referencia) { }
    public record ProveedorProductoSolicitud(Long idProveedor, String referencia) { }
    public record DisponibilidadSolicitud(boolean agotado, String motivo) { }
    public record Receta(Long idRecetaVersion, Long idProducto, Long idVarianteProducto, int numeroVersion,
                         String instrucciones, Instant fechaCreacion, List<Componente> componentes) { }
    public record Componente(Long idProductoInsumo, String nombreInsumo, Long idUnidadMedida, String unidad,
                             BigDecimal cantidad, int orden) { }
    public record ComponenteSolicitud(Long idProductoInsumo, BigDecimal cantidad) { }
    public record RecetaSolicitud(Long idVarianteProducto, String instrucciones, List<ComponenteSolicitud> componentes) { }
    public record Foto(Long idFotoProducto, String tipoContenido, long tamanoBytes, int ancho, int alto) { }
}

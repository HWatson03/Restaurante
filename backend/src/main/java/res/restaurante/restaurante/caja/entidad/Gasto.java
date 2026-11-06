package res.restaurante.restaurante.caja.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="gastos") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class Gasto extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_gasto") private Long idGasto;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_sesion_caja",nullable=false) private Long idSesionCaja;
    @Column(name="id_categoria_gasto",nullable=false) private Long idCategoriaGasto;
    @Column(nullable=false,length=240) private String descripcion;
    @Column(nullable=false,precision=18,scale=2) private BigDecimal monto;
    @Column(name="metodo_pago",nullable=false,length=16) private String metodoPago;
    @Column(name="id_proveedor") private Long idProveedor;
    @Column(name="id_recepcion_inventario") private Long idRecepcionInventario;
    @Column(name="id_producto") private Long idProducto;
    @Column(name="cantidad_inventario",precision=18,scale=6) private BigDecimal cantidadInventario;
    @Column(name="clave_idempotencia",nullable=false,length=100) private String claveIdempotencia;
    @Column(nullable=false,length=16) private String estado="REGISTRADO";
    @Column(name="fecha_comprobante") private java.time.LocalDate fechaComprobante;
    @Column(name="id_gasto_revertido") private Long idGastoRevertido;
    @Column(nullable=false) private boolean archivado=false;
    public void archivar(){archivado=true;}
    public Gasto(Long branch,Long session,Long category,String description,BigDecimal amount,String method,Long supplier,Long product,BigDecimal inventoryQuantity,java.time.LocalDate receiptDate,String key){idSucursal=branch;idSesionCaja=session;idCategoriaGasto=category;descripcion=description;monto=amount;metodoPago=method;idProveedor=supplier;idProducto=product;cantidadInventario=inventoryQuantity;fechaComprobante=receiptDate;claveIdempotencia=key;}
    public void vincularRecepcion(Long reception){idRecepcionInventario=reception;}
    public void revertir(Long original){estado="REVERSADO";idGastoRevertido=original;}
}

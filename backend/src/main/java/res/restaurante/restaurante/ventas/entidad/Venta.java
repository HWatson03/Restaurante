package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Instant;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="ventas") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class Venta extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_venta") private Long idVenta;
    @Column(name="id_pedido",nullable=false,unique=true) private Long idPedido;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_sesion_caja",nullable=false) private Long idSesionCaja;
    @Column(name="id_actor_cobro",nullable=false) private Long idActorCobro;
    @Column(name="fecha_operativa",nullable=false) private LocalDate fechaOperativa;
    @Column(name="numero_orden",nullable=false) private int numeroOrden;
    @Column(name="importe_total",nullable=false,precision=18,scale=2) private BigDecimal importeTotal;
    @Column(name="efectivo_recibido",precision=18,scale=2) private BigDecimal efectivoRecibido;
    @Column(name="clave_idempotencia",nullable=false,length=100) private String claveIdempotencia;
    @Column(name="huella_pago",nullable=false,length=64) private String huellaPago;
    @Column(name="fecha_cobro",nullable=false) private Instant fechaCobro=Instant.now();
    @Column(nullable=false) private boolean archivado=false;
    @Column(name="nombre_referencia",length=60) private String nombreReferencia;
    @Column(name="para_llevar",nullable=false) private boolean paraLlevar;
    public void identificar(String nombre,boolean llevar){nombreReferencia=nombre;paraLlevar=llevar;}
    public void archivar(){archivado=true;}
    public Venta(Long order,Long branch,Long session,Long actor,LocalDate day,int number,BigDecimal total,String key,String fingerprint,BigDecimal recibido){efectivoRecibido=recibido;idPedido=order;idSucursal=branch;idSesionCaja=session;idActorCobro=actor;fechaOperativa=day;numeroOrden=number;importeTotal=total;claveIdempotencia=key;huellaPago=fingerprint;}
}

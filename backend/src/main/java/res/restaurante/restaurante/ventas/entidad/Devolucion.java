package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="devoluciones") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class Devolucion extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_devolucion") private Long idDevolucion;
    @Column(name="id_venta",nullable=false) private Long idVenta;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_sesion_caja",nullable=false) private Long idSesionCaja;
    @Column(name="id_actor",nullable=false) private Long idActor;
    @Column(name="importe_total",nullable=false,precision=18,scale=2) private BigDecimal importeTotal;
    @Column(nullable=false,length=240) private String motivo;
    @Column(name="clave_idempotencia",nullable=false,length=100) private String claveIdempotencia;
    @Column(name="huella_contenido",nullable=false,length=64) private String huellaContenido;
    @Column(name="fecha_devolucion",nullable=false) private Instant fechaDevolucion=Instant.now();
    @Column(nullable=false) private boolean archivado=false;
    public void archivar(){archivado=true;}
    public Devolucion(Long sale,Long branch,Long session,Long actor,BigDecimal total,String reason,String key,String fingerprint){
        idVenta=sale;idSucursal=branch;idSesionCaja=session;idActor=actor;importeTotal=total;motivo=reason;claveIdempotencia=key;huellaContenido=fingerprint;
    }
}

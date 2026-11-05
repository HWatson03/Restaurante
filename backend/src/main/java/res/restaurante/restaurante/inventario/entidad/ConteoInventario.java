package res.restaurante.restaurante.inventario.entidad;

import java.time.Instant;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="conteos_inventario") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class ConteoInventario extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_conteo_inventario") private Long idConteoInventario;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="clave_idempotencia",length=100) private String claveIdempotencia;
    @Column(nullable=false,length=16) private String estado="ABIERTO";
    @Column(nullable=false,length=240) private String motivo;
    @Column(name="fecha_inicio",nullable=false) private Instant fechaInicio=Instant.now();
    @Column(name="fecha_cierre") private Instant fechaCierre;
    @Column(name="id_cerrado_por") private Long idCerradoPor;
    public ConteoInventario(Long sucursal,String motivo,String key){idSucursal=sucursal;this.motivo=motivo;claveIdempotencia=key;}
    public void cerrar(String nuevoEstado,Long actor){estado=nuevoEstado;idCerradoPor=actor;fechaCierre=Instant.now();}
}

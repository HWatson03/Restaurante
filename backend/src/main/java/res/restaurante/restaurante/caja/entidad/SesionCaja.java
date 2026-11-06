package res.restaurante.restaurante.caja.entidad;

import java.math.BigDecimal;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="sesiones_caja") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class SesionCaja extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_sesion_caja") private Long idSesionCaja;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_responsable",nullable=false) private Long idResponsable;
    @Column(nullable=false,length=16) private String estado="ABIERTA";
    @Column(name="fondo_inicial",nullable=false,precision=18,scale=2) private BigDecimal fondoInicial;
    @Column(name="id_sesion_caja_origen") private Long idSesionCajaOrigen;
    @Column(name="diferencia_fondo_anterior",precision=18,scale=2) private BigDecimal diferenciaFondoAnterior;
    @Column(name="efectivo_esperado_cierre",precision=18,scale=2) private BigDecimal efectivoEsperadoCierre;
    @Column(name="efectivo_contado_cierre",precision=18,scale=2) private BigDecimal efectivoContadoCierre;
    @Column(name="diferencia_cierre",precision=18,scale=2) private BigDecimal diferenciaCierre;
    @Column(name="fecha_apertura",nullable=false) private java.time.Instant fechaApertura=java.time.Instant.now();
    @Column(name="id_actor_apertura",nullable=false) private Long idActorApertura;
    @Column(name="fecha_cierre") private java.time.Instant fechaCierre;
    @Column(name="id_actor_cierre") private Long idActorCierre;
    @Column(name="motivo_cierre",length=240) private String motivoCierre;
    @Column(nullable=false) private boolean archivado=false;
    public void archivar(){archivado=true;}
    public SesionCaja(Long branch,Long owner,BigDecimal fund,Long actor,Long source,BigDecimal difference){idSucursal=branch;idResponsable=owner;fondoInicial=fund;idActorApertura=actor;idSesionCajaOrigen=source;diferenciaFondoAnterior=difference;}
    public void cerrar(BigDecimal expected,BigDecimal counted,Long actor,String reason){estado="CERRADA";efectivoEsperadoCierre=expected;efectivoContadoCierre=counted;diferenciaCierre=counted.subtract(expected);fechaCierre=java.time.Instant.now();idActorCierre=actor;motivoCierre=reason;}
}

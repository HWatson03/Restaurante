package res.restaurante.restaurante.ventas.entidad;

import java.math.BigDecimal;
import java.time.Instant;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity @Table(name="pedidos_borrador") @Getter @NoArgsConstructor(access=AccessLevel.PROTECTED)
public class PedidoBorrador extends AuditableEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_pedido") private Long idPedido;
    @Column(name="id_sucursal",nullable=false) private Long idSucursal;
    @Column(name="id_sesion_caja",nullable=false) private Long idSesionCaja;
    @Column(name="id_usuario",nullable=false) private Long idUsuario;
    @Column(nullable=false,length=12) private String canal;
    @Column(nullable=false,length=16) private String estado="BORRADOR";
    @Column(name="importe_total",nullable=false,precision=18,scale=2) private BigDecimal importeTotal=BigDecimal.ZERO;
    @Column(name="clave_idempotencia",nullable=false,length=100) private String claveIdempotencia;
    @Column(name="huella_creacion",nullable=false,length=64) private String huellaCreacion;
    @Column(name="revision_borrador",nullable=false) private int revisionBorrador;
    @Column(name="fecha_modificacion",nullable=false) private Instant fechaModificacion=Instant.now();
    @Column(name="fecha_expiracion_reserva",nullable=false) private Instant fechaExpiracionReserva;
    public PedidoBorrador(Long branch,Long session,Long user,String channel,String key,String fingerprint,Instant expires){
        idSucursal=branch;idSesionCaja=session;idUsuario=user;canal=channel;claveIdempotencia=key;huellaCreacion=fingerprint;fechaExpiracionReserva=expires;
    }
    public void actualizar(BigDecimal total,Instant expires){actualizar(total,expires,true);}
    public void renovarReservas(Instant expires){actualizar(importeTotal,expires,false);}
    private void actualizar(BigDecimal total,Instant expires,boolean cambios){if(!estado.equals("BORRADOR"))throw new IllegalStateException("Pedido no editable");importeTotal=total;fechaModificacion=Instant.now();fechaExpiracionReserva=expires;if(cambios)revisionBorrador++;}
    public void pagar(){estado="PAGADO";}
    public void cancelar(){estado="CANCELADO";}
}

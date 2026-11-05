package res.restaurante.restaurante.acceso.entidad;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "eventos_seguridad")
public class EventoSeguridad extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_evento_seguridad")
    private Long idEventoSeguridad;
    @Column(name = "id_actor")
    private Long idActor;
    @Column(name = "id_usuario_objetivo")
    private Long idUsuarioObjetivo;
    @Column(name = "id_sucursal")
    private Long idSucursal;
    @Column(name = "accion", nullable = false, length = 80)
    private String accion;
    @Column(name = "detalle", nullable = false, columnDefinition = "jsonb")
    private String detalle = "{}";

    protected EventoSeguridad() {
    }
}

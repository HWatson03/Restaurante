package res.restaurante.restaurante.config.audit;

import java.time.Instant;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;

/** Campos de creación/modificación para entidades que requieran trazabilidad. */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditableEntity {
    @CreatedDate
    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private Instant fechaCreacion;

    @CreatedBy
    @Column(name = "id_creado_por", updatable = false)
    private Long idCreadoPor;

    @LastModifiedDate
    @Column(name = "fecha_actualizacion", nullable = false)
    private Instant fechaActualizacion;

    @LastModifiedBy
    @Column(name = "id_actualizado_por")
    private Long idActualizadoPor;

    public Instant getFechaCreacion() { return fechaCreacion; }
    public Long getIdCreadoPor() { return idCreadoPor; }
    public Instant getFechaActualizacion() { return fechaActualizacion; }
    public Long getIdActualizadoPor() { return idActualizadoPor; }
}

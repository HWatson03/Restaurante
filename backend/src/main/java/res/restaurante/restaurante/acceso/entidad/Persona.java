package res.restaurante.restaurante.acceso.entidad;

import java.time.LocalDate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import res.restaurante.restaurante.config.audit.AuditableEntity;

@Entity
@Table(name = "personas", uniqueConstraints = @UniqueConstraint(name = "uq_personas_ci", columnNames = "ci"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Persona extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_persona")
    private Long idPersona;

    @Column(name = "ci", length = 30)
    private String ci;

    @Column(name = "nombres", nullable = false, length = 160)
    private String nombres;

    @Column(name = "paterno", length = 80)
    private String paterno;

    @Column(name = "materno", length = 80)
    private String materno;

    @Column(name = "email", length = 160)
    private String email;

    @Column(name = "telefono", length = 40)
    private String telefono;

    @Column(name = "direccion", length = 300)
    private String direccion;

    @Column(name = "fec_nacimiento")
    private LocalDate fecNacimiento;

    @Column(name = "tipo_sexo", length = 30)
    private String tipoSexo;

    public Persona(String ci, String nombres, String paterno, String materno, String email,
                   String telefono, String direccion, LocalDate fecNacimiento, String tipoSexo) {
        this.ci = limpiar(ci);
        this.nombres = limpiar(nombres);
        this.paterno = limpiar(paterno);
        this.materno = limpiar(materno);
        this.email = limpiar(email);
        this.telefono = limpiar(telefono);
        this.direccion = limpiar(direccion);
        this.fecNacimiento = fecNacimiento;
        this.tipoSexo = limpiar(tipoSexo);
    }

    public String getNombreCompleto() {
        return Stream.of(nombres, paterno, materno).filter(value -> value != null && !value.isBlank()).collect(Collectors.joining(" "));
    }

    private static String limpiar(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

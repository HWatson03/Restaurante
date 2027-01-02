package res.restaurante.restaurante;

import java.lang.reflect.Modifier;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.classreading.SimpleMetadataReaderFactory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import static org.junit.jupiter.api.Assertions.*;

class ConsultasNativasTest {
    @Test
    void consultasPersonalizadasUsanSqlNativoYBloqueosEnSql() throws Exception {
        var recursos = new PathMatchingResourcePatternResolver();
        var lector = new SimpleMetadataReaderFactory();
        int consultas = 0;
        for (var recurso : recursos.getResources("classpath*:res/restaurante/restaurante/**/*Repository.class")) {
            String nombre = lector.getMetadataReader(recurso).getClassMetadata().getClassName();
            var tipo = Class.forName(nombre, false, getClass().getClassLoader());
            for (var metodo : tipo.getDeclaredMethods()) {
                var consulta = metodo.getAnnotation(Query.class);
                if (JpaRepository.class.isAssignableFrom(tipo)
                        && Modifier.isAbstract(metodo.getModifiers()) && !metodo.isSynthetic()) {
                    assertNotNull(consulta, () -> "Falta SQL nativo explícito en " + metodo);
                }
                if (consulta == null) continue;
                consultas++;
                assertTrue(consulta.nativeQuery(), metodo::toString);
                assertFalse(metodo.isAnnotationPresent(Lock.class), metodo::toString);
            }
        }
        assertTrue(consultas > 0, "No se encontraron consultas para verificar");
    }
}

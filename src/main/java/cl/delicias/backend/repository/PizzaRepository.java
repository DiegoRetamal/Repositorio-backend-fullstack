package cl.delicias.backend.repository;

import cl.delicias.backend.model.Pizza;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PizzaRepository extends JpaRepository<Pizza, Long> {

    /** Busca por nombre o ingredientes (descripción). {@code q} vacío devuelve todo el menú. */
    @Query("""
            select p from Pizza p
            where (:soloDisponibles = false or p.disponible = true)
              and (lower(p.nombre) like lower(concat('%', :q, '%'))
                   or lower(p.descripcion) like lower(concat('%', :q, '%')))
            order by p.id
            """)
    List<Pizza> buscar(@Param("q") String q, @Param("soloDisponibles") boolean soloDisponibles);

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
}

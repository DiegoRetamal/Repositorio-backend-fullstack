package cl.delicias.backend.config;

import cl.delicias.backend.model.Pizza;
import cl.delicias.backend.repository.PizzaRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Carga el menú original (el que antes vivía en db.json) la primera vez que arranca con la BD vacía. */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String UNSPLASH = "https://images.unsplash.com/photo-";
    private static final String OPTS = "?auto=format&fit=crop&w=500&q=80";

    private final PizzaRepository pizzaRepository;

    public DataInitializer(PizzaRepository pizzaRepository) {
        this.pizzaRepository = pizzaRepository;
    }

    @Override
    public void run(String... args) {
        if (pizzaRepository.count() > 0) {
            return;
        }
        List<Pizza> menu = List.of(
                new Pizza("Pepperoni Suprema", "Doble pepperoni con queso mozzarella.", 8990, UNSPLASH + "1534308983496-4fabb1a015ee" + OPTS),
                new Pizza("Cuatro Quesos", "Mozzarella, Gorgonzola, Parmesano y Provolone.", 9490, UNSPLASH + "1604382354936-07c5d9983bd3" + OPTS),
                new Pizza("Margarita Italiana", "Tomates frescos, albahaca y aceite de oliva.", 7990, UNSPLASH + "1565299624946-b28f40a0ae38" + OPTS),
                new Pizza("BBQ Chicken", "Pollo a la parrilla, cebolla morada y salsa BBQ.", 9990, UNSPLASH + "1513104890138-7c749659a591" + OPTS),
                new Pizza("Hawaiiana Especial", "Jamón acaramelado y trozos de piña fresca.", 8490, UNSPLASH + "1565299585323-38d6b0865b47" + OPTS),
                new Pizza("Vegetariana Garden", "Pimentón, champiñones, aceitunas y choclo.", 8290, UNSPLASH + "1574071318508-1cdbab80d002" + OPTS),
                new Pizza("Napolitana Clásica", "Salsa de tomate, queso mozzarella, rodajas de tomate fresco, orégano y aceitunas negras.", 8790, UNSPLASH + "1595854341625-f33ee10dbf94" + OPTS));
        pizzaRepository.saveAll(menu);
        log.info("Menú inicial cargado: {} pizzas", menu.size());
    }
}

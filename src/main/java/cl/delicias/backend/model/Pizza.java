package cl.delicias.backend.model;

import jakarta.persistence.*;

@Entity
@Table(name = "pizzas")
public class Pizza {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String nombre;

    @Column(length = 500)
    private String descripcion;

    /** Precio en pesos chilenos (sin decimales), igual que en el frontend. */
    @Column(nullable = false)
    private Integer precio;

    @Column(length = 500)
    private String img;

    @Column(nullable = false)
    private boolean disponible = true;

    public Pizza() {
    }

    public Pizza(String nombre, String descripcion, Integer precio, String img) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.precio = precio;
        this.img = img;
    }

    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public Integer getPrecio() { return precio; }
    public void setPrecio(Integer precio) { this.precio = precio; }
    public String getImg() { return img; }
    public void setImg(String img) { this.img = img; }
    public boolean isDisponible() { return disponible; }
    public void setDisponible(boolean disponible) { this.disponible = disponible; }
}

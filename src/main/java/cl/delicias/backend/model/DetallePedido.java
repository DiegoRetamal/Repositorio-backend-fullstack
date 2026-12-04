package cl.delicias.backend.model;

import jakarta.persistence.*;

@Entity
@Table(name = "detalle_pedido")
public class DetallePedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pizza_id", nullable = false)
    private Pizza pizza;

    @Column(nullable = false)
    private Integer cantidad;

    /** Precio de la pizza al momento de comprar: si el menú cambia, el historial no. */
    @Column(nullable = false)
    private Integer precioUnitario;

    @Column(nullable = false)
    private Integer subtotal;

    public DetallePedido() {
    }

    public DetallePedido(Pizza pizza, Integer cantidad) {
        this.pizza = pizza;
        this.cantidad = cantidad;
        this.precioUnitario = pizza.getPrecio();
        this.subtotal = pizza.getPrecio() * cantidad;
    }

    public Long getId() { return id; }
    public Pedido getPedido() { return pedido; }
    public void setPedido(Pedido pedido) { this.pedido = pedido; }
    public Pizza getPizza() { return pizza; }
    public Integer getCantidad() { return cantidad; }
    public Integer getPrecioUnitario() { return precioUnitario; }
    public Integer getSubtotal() { return subtotal; }
}

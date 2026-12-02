package cl.duoc.ms_ordenes.service;

import cl.duoc.ms_ordenes.dto.OrdenCreateRequestDto;
import cl.duoc.ms_ordenes.model.ItemOrden;
import cl.duoc.ms_ordenes.model.Orden;
import cl.duoc.ms_ordenes.repository.OrdenRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrdenService {

    private final OrdenRepository ordenRepository;
    private final EntityManager entityManager;

    public record ResultadoCreacion(Orden orden, boolean creada) {}

    public ResultadoCreacion crearOrden(OrdenCreateRequestDto request) {
        Optional<Orden> ordenExistente = ordenRepository.findByCodigoPedidoAndComercioId(
                request.codigoPedido(),
                request.comercioId()
        );

        if (ordenExistente.isPresent()) {
            return new ResultadoCreacion(ordenExistente.get(), false);
        }

        Orden orden = Orden.builder()
                .id(idDeOrden(request.id()))
                .codigoPedido(request.codigoPedido())
                .comercioId(request.comercioId())
                .estado("LISTA_PARA_PICKING")
                .build();

        request.items().forEach(item -> orden.getItems().add(ItemOrden.builder()
                .productoId(item.productoId())
                .cantidad(item.cantidad())
                .orden(orden)
                .build()));

        try {
            return new ResultadoCreacion(ordenRepository.saveAndFlush(orden), true);
        } catch (DataIntegrityViolationException e) {
            // Otro request creó la misma orden al mismo tiempo (SQS puede duplicar):
            // se devuelve la existente en vez de un 500
            entityManager.clear();
            return ordenRepository.findByCodigoPedidoAndComercioId(
                            request.codigoPedido(), request.comercioId())
                    .map(existente -> new ResultadoCreacion(existente, false))
                    .orElseThrow(() -> e);
        }
    }

    /** Usa el id recibido si viene (debe ser UUID); si no, genera uno nuevo. */
    private String idDeOrden(String id) {
        if (id == null || id.isBlank()) {
            return UUID.randomUUID().toString();
        }
        // UUID.fromString lanza IllegalArgumentException -> 400 en GlobalExceptionHandler
        return UUID.fromString(id).toString();
    }

    public List<Orden> listarTodas() {
        return ordenRepository.findAll();
    }

    public Optional<Orden> obtenerPorId(String id) {
        return ordenRepository.findById(id);
    }

    public List<Orden> obtenerOrdenesDisponibles() {
        return ordenRepository.findByEstado("LISTA_PARA_PICKING");
    }
}

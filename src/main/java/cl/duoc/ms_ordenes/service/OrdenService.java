package cl.duoc.ms_ordenes.service;

import cl.duoc.ms_ordenes.model.Orden;
import cl.duoc.ms_ordenes.repository.OrdenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class OrdenService {

    private final OrdenRepository ordenRepository;

    public record ResultadoCreacion(Orden orden, boolean creada) {}

    public ResultadoCreacion crearOrden(Orden orden) {
        Optional<Orden> ordenExistente = ordenRepository.findByCodigoPedidoAndComercioId(
                orden.getCodigoPedido(),
                orden.getComercioId()
        );

        if (ordenExistente.isPresent()) {
            return new ResultadoCreacion(ordenExistente.get(), false);
        }

        orden.setEstado("LISTA_PARA_PICKING");
        Orden nueva = ordenRepository.save(orden);
        return new ResultadoCreacion(nueva, true);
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
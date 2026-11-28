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

    public Orden crearOrden(Orden orden) {
        // 1. Control de Idempotencia: Verificar si el pedido ya existe para este comercio
        Optional<Orden> ordenExistente = ordenRepository.findByCodigoPedidoAndComercioId(
                orden.getCodigoPedido(),
                orden.getComercioId()
        );

        // Si la Lambda reintentó el mensaje SQS, devolvemos la orden ya creada sin duplicar
        if (ordenExistente.isPresent()) {
            return ordenExistente.get();
        }

        // 2. Como la Lambda ya reservó el stock antes de llamar a ms-ordenes,
        // la orden nace lista para despacho
        orden.setEstado("LISTA_PARA_PICKING");
        return ordenRepository.save(orden);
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
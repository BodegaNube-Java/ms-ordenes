package cl.duoc.ms_ordenes.controller;

import cl.duoc.ms_ordenes.dto.OrdenCreateRequestDto;
import cl.duoc.ms_ordenes.dto.OrdenResponseDto;
import cl.duoc.ms_ordenes.model.Orden;
import cl.duoc.ms_ordenes.service.OrdenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ordenes")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class OrdenController {

    private final OrdenService ordenService;

    // 201 si se creó, 200 si ya existía (idempotente por codigoPedido + comercioId)
    @PostMapping
    public ResponseEntity<OrdenResponseDto> crearOrden(@Valid @RequestBody OrdenCreateRequestDto request) {
        OrdenService.ResultadoCreacion resultado = ordenService.crearOrden(request);
        OrdenResponseDto body = OrdenResponseDto.desde(resultado.orden());
        if (resultado.creada()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(body);
        }
        return ResponseEntity.ok(body);
    }

    @GetMapping
    public ResponseEntity<List<Orden>> listarOrdenes() {
        return ResponseEntity.ok(ordenService.listarTodas());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Orden> obtenerOrdenPorId(@PathVariable String id) {
        return ordenService.obtenerPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/disponibles")
    public ResponseEntity<List<Orden>> obtenerOrdenesDisponibles() {
        return ResponseEntity.ok(ordenService.obtenerOrdenesDisponibles());
    }
}
package cl.duoc.ms_ordenes.controller;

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
@PostMapping
    public ResponseEntity<Orden> crearOrden(@Valid @RequestBody Orden orden) {
        OrdenService.ResultadoCreacion resultado = ordenService.crearOrden(orden);
        if (resultado.creada()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(resultado.orden());
        }
        return ResponseEntity.ok(resultado.orden());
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
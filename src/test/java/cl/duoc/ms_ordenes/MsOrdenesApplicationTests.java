package cl.duoc.ms_ordenes;

import cl.duoc.ms_ordenes.model.Orden;
import cl.duoc.ms_ordenes.repository.OrdenRepository;
import cl.duoc.ms_ordenes.service.OrdenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class MsOrdenesApplicationTests {

    @Autowired
    private OrdenService ordenService;

    @Autowired
    private OrdenRepository ordenRepository;

    @BeforeEach
    void limpiarBaseDeDatos() {
        ordenRepository.deleteAll();
    }

    @Test
    void contextLoads() {
        assertNotNull(ordenService);
    }

    @Test
    void crearOrden_esIdempotenteParaMismoPedidoYComercio() {
        Orden primeraPeticion = new Orden();
        primeraPeticion.setCodigoPedido("PED-1001");
        primeraPeticion.setComercioId("COM-01");

        Orden ordenCreada = ordenService.crearOrden(primeraPeticion);
        assertNotNull(ordenCreada.getId());
        assertEquals("LISTA_PARA_PICKING", ordenCreada.getEstado());

        // Simula reintento de mensaje SQS desde Lambda con el mismo codigoPedido y comercioId
        Orden reintentoSqs = new Orden();
        reintentoSqs.setCodigoPedido("PED-1001");
        reintentoSqs.setComercioId("COM-01");

        Orden ordenDuplicada = ordenService.crearOrden(reintentoSqs);

        assertEquals(ordenCreada.getId(), ordenDuplicada.getId());
        assertEquals(1, ordenRepository.count(), "No debe duplicar la orden ante reintentos");
    }

    @Test
    void obtenerOrdenesDisponibles_retornaSoloListasParaPicking() {
        Orden disponible = new Orden();
        disponible.setCodigoPedido("PED-2001");
        disponible.setComercioId("COM-01");
        ordenService.crearOrden(disponible);

        Orden enProceso = new Orden();
        enProceso.setCodigoPedido("PED-2002");
        enProceso.setComercioId("COM-01");
        enProceso.setEstado("EN_PICKING");
        ordenRepository.save(enProceso);

        List<Orden> disponibles = ordenService.obtenerOrdenesDisponibles();

        assertEquals(1, disponibles.size());
        assertEquals("PED-2001", disponibles.get(0).getCodigoPedido());
        assertEquals("LISTA_PARA_PICKING", disponibles.get(0).getEstado());
    }
}
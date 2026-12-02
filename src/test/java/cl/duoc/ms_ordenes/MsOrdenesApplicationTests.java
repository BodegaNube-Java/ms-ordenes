package cl.duoc.ms_ordenes;

import cl.duoc.ms_ordenes.dto.ItemOrdenDto;
import cl.duoc.ms_ordenes.dto.OrdenCreateRequestDto;
import cl.duoc.ms_ordenes.model.Orden;
import cl.duoc.ms_ordenes.repository.OrdenRepository;
import cl.duoc.ms_ordenes.service.OrdenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MsOrdenesApplicationTests {

    @Autowired
    private MockMvc mockMvc;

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
    void postOrden_esIdempotente_devuelve201YLuego200ConMismoId() throws Exception {
        String payload = """
                {
                  "codigoPedido": "PED-1001",
                  "comercioId": "COM-01",
                  "items": [{ "productoId": "7f1c2a3e-1111-4a2b-9c3d-000000000001", "cantidad": 2 }]
                }
                """;

        // 1. Primer POST -> debe responder 201 Created
        MvcResult primerResultado = mockMvc.perform(post("/api/v1/ordenes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.estado").value("LISTA_PARA_PICKING"))
                .andReturn();

        String bodyPrimero = primerResultado.getResponse().getContentAsString();
        String idCreado = com.jayway.jsonpath.JsonPath.read(bodyPrimero, "$.id");

        // 2. Segundo POST con el mismo pedido -> debe responder 200 OK y el mismo id
        mockMvc.perform(post("/api/v1/ordenes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(idCreado))
                .andExpect(jsonPath("$.codigoPedido").value("PED-1001"));

        assertEquals(1, ordenRepository.count(), "No debe duplicar la orden ante reintentos");
    }

    @Test
    void postOrden_conIdLoUsaComoIdDeLaOrden() throws Exception {
        String id = UUID.randomUUID().toString();
        String payload = """
                {
                  "id": "%s",
                  "codigoPedido": "PED-3001",
                  "comercioId": "COM-01",
                  "items": [{ "productoId": "7f1c2a3e-1111-4a2b-9c3d-000000000001", "cantidad": 1 }]
                }
                """.formatted(id);

        mockMvc.perform(post("/api/v1/ordenes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void postOrden_conIdQueNoEsUuidDevuelve400() throws Exception {
        String payload = """
                {
                  "id": "no-es-uuid",
                  "codigoPedido": "PED-3002",
                  "comercioId": "COM-01",
                  "items": [{ "productoId": "7f1c2a3e-1111-4a2b-9c3d-000000000001", "cantidad": 1 }]
                }
                """;

        mockMvc.perform(post("/api/v1/ordenes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postOrden_sinItemsDevuelve400() throws Exception {
        String payload = """
                { "codigoPedido": "PED-3003", "comercioId": "COM-01" }
                """;

        mockMvc.perform(post("/api/v1/ordenes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getOrdenesDisponibles_retorna200YSoloListasParaPicking() throws Exception {
        ordenService.crearOrden(new OrdenCreateRequestDto(
                null, "PED-2001", "COM-01",
                List.of(new ItemOrdenDto("7f1c2a3e-1111-4a2b-9c3d-000000000001", 1))));

        Orden enProceso = new Orden();
        enProceso.setId(UUID.randomUUID().toString());
        enProceso.setCodigoPedido("PED-2002");
        enProceso.setComercioId("COM-01");
        enProceso.setEstado("EN_PICKING");
        ordenRepository.save(enProceso);

        mockMvc.perform(get("/api/v1/ordenes/disponibles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].codigoPedido").value("PED-2001"))
                .andExpect(jsonPath("$[0].estado").value("LISTA_PARA_PICKING"));
    }
}
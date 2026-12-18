package cl.duoc.ejemplo.ms.administracion.archivos.compra;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/compras")
public class CompraController {

    private final CompraService compraService;

    public CompraController(CompraService compraService) {
        this.compraService = compraService;
    }

    @GetMapping("/resumen")
    public ResponseEntity<Map<String, Object>> generarResumen(
            @RequestParam Long eventoId,
            @RequestParam int cantidadEntradas) {

        return ResponseEntity.ok(
                compraService.generarResumen(
                        eventoId, cantidadEntradas));
    }

    @PostMapping("/confirmar")
    public ResponseEntity<CompraRespuesta> confirmarCompra(
            @RequestBody CompraSolicitud solicitud,
            Authentication authentication)
            throws IOException {

        if (solicitud == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Solicitud de compra obligatoria");
        }

        String correoAutenticado;

        if (authentication instanceof JwtAuthenticationToken jwt) {

            correoAutenticado =
                    jwt.getToken().getClaimAsString("email");

            if (correoAutenticado == null ||
                    correoAutenticado.isBlank()) {

                List<String> correos =
                        jwt.getToken().getClaimAsStringList("emails");

                if (correos != null && !correos.isEmpty()) {
                    correoAutenticado = correos.get(0);
                }
            }

        } else {
            correoAutenticado =
                    authentication.getName() + "@correo.cl";
        }

        if (correoAutenticado == null ||
                correoAutenticado.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "No se pudo identificar el correo del usuario");
        }

        if (!correoAutenticado.equalsIgnoreCase(
                solicitud.correoCliente())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "El correo no corresponde al usuario autenticado");
        }

        CompraRespuesta respuesta =
                compraService.confirmarCompra(solicitud);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(respuesta);
    }
}
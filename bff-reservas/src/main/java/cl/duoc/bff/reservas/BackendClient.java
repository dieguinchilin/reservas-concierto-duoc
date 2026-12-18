package cl.duoc.bff.reservas;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class BackendClient {

    private final RestClient restClient;
    private final RestClient consumidorClient;

    public BackendClient(
            @Value("${reservas.backend.url}")
            String backendUrl,

            @Value("${reservas.consumidor.url}")
            String consumidorUrl) {

        this.restClient = RestClient.builder()
                .baseUrl(backendUrl)
                .build();

        this.consumidorClient = RestClient.builder()
                .baseUrl(consumidorUrl)
                .build();
    }

    // CONSULTAS AL MICROSERVICIO PRINCIPAL
    public ResponseEntity<byte[]> get(
            String ruta, String token) {

        return ejecutar(
                restClient,
                HttpMethod.GET,
                ruta,
                token,
                null);
    }

    // OPERACIONES DEL MICROSERVICIO PRINCIPAL
    public ResponseEntity<byte[]> post(
            String ruta, String token, Object body) {

        return ejecutar(
                restClient,
                HttpMethod.POST,
                ruta,
                token,
                body);
    }

    // COMUNICACION CON EL CONSUMIDOR INDEPENDIENTE
    public ResponseEntity<byte[]> postConsumidor(
            String ruta, String token, Object body) {

        return ejecutar(
                consumidorClient,
                HttpMethod.POST,
                ruta,
                token,
                body);
    }

    // EJECUCION DE SOLICITUDES HTTP CON JWT
    private ResponseEntity<byte[]> ejecutar(
            RestClient cliente,
            HttpMethod metodo,
            String ruta,
            String token,
            Object body) {

        RestClient.RequestBodySpec solicitud =
                cliente.method(metodo)
                        .uri(ruta)
                        .headers(headers ->
                            headers.setBearerAuth(token));

        if (body != null) {
            solicitud.contentType(
                    MediaType.APPLICATION_JSON);
            solicitud.body(body);
        }

        return solicitud.exchange(
                (request, response) -> {

                    byte[] contenido =
                            response.getBody().readAllBytes();

                    return ResponseEntity
                            .status(response.getStatusCode())
                            .headers(headers -> {
                                headers.addAll(
                                    response.getHeaders());

                                headers.remove(
                                    "Transfer-Encoding");

                                headers.remove(
                                    "Connection");

                                headers.remove(
                                    "Content-Length");
                            })
                            .body(contenido);
                });
    }
}
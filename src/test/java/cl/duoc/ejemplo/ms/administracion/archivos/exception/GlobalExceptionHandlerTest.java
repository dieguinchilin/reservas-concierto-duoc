package cl.duoc.ejemplo.ms.administracion.archivos.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import cl.duoc.ejemplo.ms.administracion.archivos.dto.ErrorResponse;

import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private WebRequest request;

    @BeforeEach
    void configurar() {

        handler = new GlobalExceptionHandler();

        MockHttpServletRequest solicitud =
                new MockHttpServletRequest(
                        "GET", "/api/reservas");

        request = new ServletWebRequest(solicitud);
    }

    // 1. BUCKET NO ENCONTRADO

    @Test
    void debeControlarBucketNoEncontrado() {

        NoSuchBucketException ex =
                NoSuchBucketException.builder().build();

        verificar(
                handler.handleNoSuchBucketException(ex, request),
                HttpStatus.NOT_FOUND);
    }

    // 2. OBJETO NO ENCONTRADO

    @Test
    void debeControlarObjetoNoEncontrado() {

        NoSuchKeyException ex =
                NoSuchKeyException.builder().build();

        verificar(
                handler.handleNoSuchKeyException(ex, request),
                HttpStatus.NOT_FOUND);
    }

    // 3. BUCKET PERSONALIZADO

    @Test
    void debeControlarBucketPersonalizado() {

        S3BucketNotFoundException ex =
                new S3BucketNotFoundException(
                        "bucket-prueba", errorS3(404));

        verificar(
                handler.handleS3BucketNotFoundException(ex, request),
                HttpStatus.NOT_FOUND);
    }

    // 4. OBJETO PERSONALIZADO

    @Test
    void debeControlarObjetoPersonalizado() {

        S3ObjectNotFoundException ex =
                new S3ObjectNotFoundException(
                        "ticket.pdf",
                        "bucket-prueba",
                        errorS3(404));

        verificar(
                handler.handleS3ObjectNotFoundException(ex, request),
                HttpStatus.NOT_FOUND);
    }

    // 5. ACCESO DENEGADO

    @Test
    void debeControlarAccesoDenegado() {

        S3AccessDeniedException ex =
                new S3AccessDeniedException(
                        "Acceso denegado", errorS3(403));

        verificar(
                handler.handleS3AccessDeniedException(ex, request),
                HttpStatus.FORBIDDEN);
    }

    // 6. ERROR DE SUBIDA

    @Test
    void debeControlarErrorSubida() {

        S3UploadException ex =
                new S3UploadException(
                        "Error al subir archivo", errorS3(500));

        verificar(
                handler.handleS3UploadException(ex, request),
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // 7. ERROR DE OPERACION

    @Test
    void debeControlarErrorOperacion() {

        S3OperationException ex =
                new S3OperationException(
                        "Error de operacion", errorS3(500));

        verificar(
                handler.handleS3OperationException(ex, request),
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // 8. ARCHIVO INVALIDO

    @Test
    void debeControlarArchivoInvalido() {

        InvalidFileException ex =
                new InvalidFileException("Archivo invalido");

        verificar(
                handler.handleInvalidFileException(ex, request),
                HttpStatus.BAD_REQUEST);
    }

    // 9. ARCHIVO DEMASIADO GRANDE

    @Test
    void debeControlarArchivoGrande() {

        MaxUploadSizeExceededException ex =
                new MaxUploadSizeExceededException(1024);

        verificar(
                handler.handleMaxUploadSizeExceededException(
                        ex, request),
                HttpStatus.PAYLOAD_TOO_LARGE);
    }

    // 10. ERROR S3 CON CODIGO VALIDO

    @Test
    void debeControlarErrorS3Valido() {

        verificar(
                handler.handleS3Exception(errorS3(403), request),
                HttpStatus.FORBIDDEN);
    }

    // 11. ERROR S3 CON CODIGO DESCONOCIDO

    @Test
    void debeControlarCodigoDesconocido() {

        verificar(
                handler.handleS3Exception(errorS3(999), request),
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // 12. ERROR S3 CON DETALLES

    @Test
    void debeControlarErrorS3ConDetalles() {

        AwsErrorDetails detalles =
                AwsErrorDetails.builder()
                        .errorCode("AccessDenied")
                        .errorMessage("Permiso denegado")
                        .serviceName("S3")
                        .build();

        S3Exception.Builder builder = S3Exception.builder();

        builder.statusCode(403);
        builder.message("Error de AWS");
        builder.awsErrorDetails(detalles);

        S3Exception ex = (S3Exception) builder.build();

        ResponseEntity<ErrorResponse> respuesta =
                handler.handleS3Exception(ex, request);

        verificar(respuesta, HttpStatus.FORBIDDEN);

        assertEquals("Permiso denegado",
                respuesta.getBody().getDetails());
    }

    // 13. ERROR HTTP 404

    @Test
    void debeControlarErrorHttp404() {

        ResponseStatusException ex =
                new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reserva no encontrada");

        verificar(
                handler.handleResponseStatusException(ex, request),
                HttpStatus.NOT_FOUND);
    }

    // 14. ERROR HTTP 400

    @Test
    void debeControlarErrorHttp400() {

        ResponseStatusException ex =
                new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Datos incorrectos");

        verificar(
                handler.handleResponseStatusException(ex, request),
                HttpStatus.BAD_REQUEST);
    }

    // 15. RUTA INEXISTENTE

    @Test
    void debeControlarRutaInexistente() {

        NoResourceFoundException ex =
                new NoResourceFoundException(
                        HttpMethod.GET,
                        "/ruta-inexistente");

        verificar(
                handler.handleNoResourceFoundException(ex, request),
                HttpStatus.NOT_FOUND);
    }

    // 16. ERROR GENERICO

    @Test
    void debeControlarErrorGenerico() {

        Exception ex =
                new RuntimeException("Error inesperado");

        verificar(
                handler.handleGlobalException(ex, request),
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // METODO AUXILIAR PARA VALIDAR RESPUESTAS

    private void verificar(
            ResponseEntity<ErrorResponse> respuesta,
            HttpStatus estado) {

        assertNotNull(respuesta);
        assertEquals(estado, respuesta.getStatusCode());

        ErrorResponse cuerpo = respuesta.getBody();

        assertNotNull(cuerpo);
        assertEquals(estado.value(), cuerpo.getStatus());
        assertEquals("/api/reservas", cuerpo.getPath());
        assertNotNull(cuerpo.getTimestamp());
        assertNotNull(cuerpo.getMessage());
        assertNotNull(cuerpo.getError());
    }

    // GENERAR EXCEPCION REAL DE AWS

    private S3Exception errorS3(int codigo) {

        S3Exception.Builder builder = S3Exception.builder();

        builder.statusCode(codigo);
        builder.message("Error simulado de AWS");

        return (S3Exception) builder.build();
    }
}
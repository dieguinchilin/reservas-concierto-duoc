package cl.duoc.ejemplo.ms.administracion.archivos.exception;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import cl.duoc.ejemplo.ms.administracion.archivos.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // BUCKET NO ENCONTRADO
    @ExceptionHandler(NoSuchBucketException.class)
    public ResponseEntity<ErrorResponse> handleNoSuchBucketException(
            NoSuchBucketException ex, WebRequest request) {

        log.error("Bucket no encontrado: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.NOT_FOUND.value())
                .error("Bucket Not Found")
                .message("El bucket especificado no existe en S3")
                .details(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    // OBJETO NO ENCONTRADO
    @ExceptionHandler(NoSuchKeyException.class)
    public ResponseEntity<ErrorResponse> handleNoSuchKeyException(
            NoSuchKeyException ex, WebRequest request) {

        log.error("Objeto no encontrado: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.NOT_FOUND.value())
                .error("Object Not Found")
                .message("El objeto especificado no existe en el bucket")
                .details(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    // BUCKET NO ENCONTRADO PERSONALIZADO
    @ExceptionHandler(S3BucketNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleS3BucketNotFoundException(
            S3BucketNotFoundException ex, WebRequest request) {

        log.error("Bucket no encontrado: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.NOT_FOUND.value())
                .error("Bucket Not Found")
                .message(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    // OBJETO NO ENCONTRADO PERSONALIZADO
    @ExceptionHandler(S3ObjectNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleS3ObjectNotFoundException(
            S3ObjectNotFoundException ex, WebRequest request) {

        log.error("Objeto no encontrado: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.NOT_FOUND.value())
                .error("Object Not Found")
                .message(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    // ACCESO DENEGADO A S3
    @ExceptionHandler(S3AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleS3AccessDeniedException(
            S3AccessDeniedException ex, WebRequest request) {

        log.error("Acceso denegado: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.FORBIDDEN.value())
                .error("Access Denied")
                .message(ex.getMessage())
                .details("Verifique las credenciales y permisos de IAM en AWS")
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, HttpStatus.FORBIDDEN);
    }

    // ERROR AL SUBIR ARCHIVOS
    @ExceptionHandler(S3UploadException.class)
    public ResponseEntity<ErrorResponse> handleS3UploadException(
            S3UploadException ex, WebRequest request) {

        log.error("Error al subir archivo: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Upload Failed")
                .message(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(
                error, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // ERROR EN OPERACIONES S3
    @ExceptionHandler(S3OperationException.class)
    public ResponseEntity<ErrorResponse> handleS3OperationException(
            S3OperationException ex, WebRequest request) {

        log.error("Error en operación S3: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("S3 Operation Failed")
                .message(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(
                error, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // ARCHIVO INVALIDO
    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ErrorResponse> handleInvalidFileException(
            InvalidFileException ex, WebRequest request) {

        log.error("Archivo inválido: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Invalid File")
                .message(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    // ARCHIVO DEMASIADO GRANDE
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException ex, WebRequest request) {

        log.error("Archivo excede tamaño máximo: {}", ex.getMessage());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.PAYLOAD_TOO_LARGE.value())
                .error("File Too Large")
                .message("El archivo excede el tamaño máximo permitido")
                .details(ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(
                error, HttpStatus.PAYLOAD_TOO_LARGE);
    }

    // EXCEPCIONES GENERALES DE S3
    @ExceptionHandler(S3Exception.class)
    public ResponseEntity<ErrorResponse> handleS3Exception(
            S3Exception ex, WebRequest request) {

        log.error("Error de S3: {} - Código: {}",
                ex.getMessage(), ex.statusCode());

        HttpStatus status = HttpStatus.resolve(ex.statusCode());

        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(status.value())
                .error("S3 Error")
                .message("Error al realizar la operación en S3")
                .details(ex.awsErrorDetails() != null
                        ? ex.awsErrorDetails().errorMessage()
                        : ex.getMessage())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, status);
    }

    // MANEJO CORRECTO DE ERRORES HTTP
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(
            ResponseStatusException ex, WebRequest request) {

        log.warn("Error HTTP: {} - {}",
                ex.getStatusCode(), ex.getReason());

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(ex.getStatusCode().value())
                .error(ex.getStatusCode().toString())
                .message(ex.getReason())
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, ex.getStatusCode());
    }

    // RUTA O RECURSO NO ENCONTRADO
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFoundException(
            NoResourceFoundException ex, WebRequest request) {

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.NOT_FOUND.value())
                .error("Not Found")
                .message("La ruta solicitada no existe")
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    // EXCEPCIONES GENERICAS
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGlobalException(
            Exception ex, WebRequest request) {

        log.error("Error inesperado: {}", ex.getMessage(), ex);

        ErrorResponse error = ErrorResponse.builder()
                .timestamp(LocalDateTime.now(ZoneOffset.UTC))
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Internal Server Error")
                .message("Ha ocurrido un error inesperado en el servidor")
                .path(getPath(request))
                .build();

        return new ResponseEntity<>(
                error, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    // EXTRAER RUTA DE LA PETICION
    private String getPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
}

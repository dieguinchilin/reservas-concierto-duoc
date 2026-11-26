
package cl.duoc.ejemplo.ms.administracion.archivos.service;

import java.io.IOException;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cl.duoc.ejemplo.ms.administracion.archivos.exception.*;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

class AwsS3ServiceTest {

    private S3Client s3Client;
    private AwsS3Service servicio;

    private static final String BUCKET = "bucket-prueba";
    private static final String KEY = "tickets/ticket.pdf";
    private static final String DESTINO = "tickets/nuevo.pdf";

    private final byte[] contenido = {1, 2, 3};

    @BeforeEach
    void configurar() {
        s3Client = mock(S3Client.class);
        servicio = new AwsS3Service(s3Client);
    }

    // PRUEBAS DE LISTADO

    @Test
    void debeListarArchivos() {

        S3Object objeto = S3Object.builder()
                .key(KEY)
                .size(3L)
                .lastModified(Instant.now())
                .build();

        ListObjectsV2Response respuesta =
                ListObjectsV2Response.builder()
                        .contents(objeto)
                        .build();

        when(s3Client.listObjectsV2(
                any(ListObjectsV2Request.class)))
                .thenReturn(respuesta);

        assertEquals(1, servicio.listObjects(BUCKET).size());
    }

    @Test
    void debeListarBucketVacio() {

        when(s3Client.listObjectsV2(
                any(ListObjectsV2Request.class)))
                .thenReturn(ListObjectsV2Response.builder().build());

        assertTrue(servicio.listObjects(BUCKET).isEmpty());
    }

    @Test
    void debeListarObjetoSinFecha() {

        S3Object objeto = S3Object.builder()
                .key(KEY)
                .size(3L)
                .build();

        when(s3Client.listObjectsV2(
                any(ListObjectsV2Request.class)))
                .thenReturn(ListObjectsV2Response.builder()
                        .contents(objeto)
                        .build());

        assertEquals(1, servicio.listObjects(BUCKET).size());
    }

    @Test
    void debeRechazarListadoBucketInexistente() {

        when(s3Client.listObjectsV2(
                any(ListObjectsV2Request.class)))
                .thenThrow(NoSuchBucketException.builder().build());

        assertThrows(S3BucketNotFoundException.class,
                () -> servicio.listObjects(BUCKET));
    }

    @Test
    void debeRechazarListadoSinPermisos() {

        S3Exception error = errorS3(403);

        when(s3Client.listObjectsV2(
                any(ListObjectsV2Request.class)))
                .thenThrow(error);

        assertThrows(S3AccessDeniedException.class,
                () -> servicio.listObjects(BUCKET));
    }

    @Test
    void debeControlarErrorGeneralListado() {

        S3Exception error = errorS3(500);

        when(s3Client.listObjectsV2(
                any(ListObjectsV2Request.class)))
                .thenThrow(error);

        assertThrows(S3OperationException.class,
                () -> servicio.listObjects(BUCKET));
    }

    // PRUEBAS DE DESCARGA

    @Test
    void debeDescargarArchivo() {

        ResponseBytes<GetObjectResponse> respuesta =
                ResponseBytes.fromByteArray(
                        GetObjectResponse.builder().build(),
                        contenido);

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)))
                .thenReturn(respuesta);

        assertArrayEquals(contenido,
                servicio.downloadAsBytes(BUCKET, KEY));
    }

    @Test
    void debeRechazarDescargaBucketInexistente() {

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)))
                .thenThrow(NoSuchBucketException.builder().build());

        assertThrows(S3BucketNotFoundException.class,
                () -> servicio.downloadAsBytes(BUCKET, KEY));
    }

    @Test
    void debeRechazarArchivoInexistente() {

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().build());

        assertThrows(S3ObjectNotFoundException.class,
                () -> servicio.downloadAsBytes(BUCKET, KEY));
    }

    @Test
    void debeRechazarDescargaSinPermisos() {

        S3Exception error = errorS3(403);

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)))
                .thenThrow(error);

        assertThrows(S3AccessDeniedException.class,
                () -> servicio.downloadAsBytes(BUCKET, KEY));
    }

    @Test
    void debeControlarErrorGeneralDescarga() {

        S3Exception error = errorS3(500);

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)))
                .thenThrow(error);

        assertThrows(S3OperationException.class,
                () -> servicio.downloadAsBytes(BUCKET, KEY));
    }

    // PRUEBAS DE SUBIDA DE ARCHIVOS

    @Test
    void debeSubirArchivoCorrectamente() {

        servicio.upload(BUCKET, KEY, archivoValido());

        verify(s3Client).putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class));
    }

    @Test
    void debeRechazarArchivoNulo() {

        assertThrows(InvalidFileException.class,
                () -> servicio.upload(BUCKET, KEY, null));
    }

    @Test
    void debeRechazarArchivoVacio() {

        MockMultipartFile archivo = new MockMultipartFile(
                "file", "ticket.pdf",
                "application/pdf", new byte[0]);

        assertThrows(InvalidFileException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    @Test
    void debeRechazarNombreNulo() {

        MultipartFile archivo = mock(MultipartFile.class);

        when(archivo.isEmpty()).thenReturn(false);
        when(archivo.getOriginalFilename()).thenReturn(null);

        assertThrows(InvalidFileException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    @Test
    void debeRechazarNombreVacio() {

        MockMultipartFile archivo = new MockMultipartFile(
                "file", " ",
                "application/pdf", contenido);

        assertThrows(InvalidFileException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    @Test
    void debeRechazarTamanoCero() {

        MultipartFile archivo = mock(MultipartFile.class);

        when(archivo.isEmpty()).thenReturn(false);
        when(archivo.getOriginalFilename())
                .thenReturn("ticket.pdf");
        when(archivo.getSize()).thenReturn(0L);

        assertThrows(InvalidFileException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    @Test
    void debeRechazarSubidaBucketInexistente() {

        MockMultipartFile archivo = archivoValido();

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)))
                .thenThrow(NoSuchBucketException.builder().build());

        assertThrows(S3BucketNotFoundException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    @Test
    void debeRechazarSubidaSinPermisos() {

        S3Exception error = errorS3(403);
        MockMultipartFile archivo = archivoValido();

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)))
                .thenThrow(error);

        assertThrows(S3AccessDeniedException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    @Test
    void debeControlarErrorGeneralSubida() {

        S3Exception error = errorS3(500);
        MockMultipartFile archivo = archivoValido();

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)))
                .thenThrow(error);

        assertThrows(S3UploadException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    @Test
    void debeControlarErrorLecturaArchivo() throws IOException {

        MultipartFile archivo = mock(MultipartFile.class);

        when(archivo.isEmpty()).thenReturn(false);
        when(archivo.getOriginalFilename())
                .thenReturn("ticket.pdf");
        when(archivo.getSize()).thenReturn(3L);
        when(archivo.getInputStream())
                .thenThrow(new IOException("Error de lectura"));

        assertThrows(S3UploadException.class,
                () -> servicio.upload(BUCKET, KEY, archivo));
    }

    // PRUEBAS DE TICKETS PDF

    @Test
    void debeSubirTicketPdf() {

        servicio.subirTicketPdf(BUCKET, KEY, contenido);

        verify(s3Client).putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class));
    }

    @Test
    void debeRechazarTicketNulo() {

        assertThrows(InvalidFileException.class,
                () -> servicio.subirTicketPdf(BUCKET, KEY, null));
    }

    @Test
    void debeRechazarTicketVacio() {

        byte[] contenidoVacio = new byte[0];

        assertThrows(InvalidFileException.class,
                () -> servicio.subirTicketPdf(
                        BUCKET, KEY, contenidoVacio));
    }

    @Test
    void debeRechazarTicketSinPermisos() {

        S3Exception error = errorS3(403);

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)))
                .thenThrow(error);

        assertThrows(S3AccessDeniedException.class,
                () -> servicio.subirTicketPdf(
                        BUCKET, KEY, contenido));
    }

    @Test
    void debeControlarErrorSubidaTicket() {

        S3Exception error = errorS3(500);

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)))
                .thenThrow(error);

        assertThrows(S3UploadException.class,
                () -> servicio.subirTicketPdf(
                        BUCKET, KEY, contenido));
    }

    // PRUEBAS DE MOVIMIENTO

    @Test
    void debeMoverArchivoCorrectamente() {

        servicio.moveObject(BUCKET, KEY, DESTINO);

        verify(s3Client).copyObject(
                any(CopyObjectRequest.class));

        verify(s3Client).deleteObject(
                any(DeleteObjectRequest.class));
    }

    @Test
    void debeRechazarMovimientoBucketInexistente() {

        when(s3Client.copyObject(
                any(CopyObjectRequest.class)))
                .thenThrow(NoSuchBucketException.builder().build());

        assertThrows(S3BucketNotFoundException.class,
                () -> servicio.moveObject(BUCKET, KEY, DESTINO));
    }

    @Test
    void debeRechazarMovimientoArchivoInexistente() {

        when(s3Client.copyObject(
                any(CopyObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().build());

        assertThrows(S3ObjectNotFoundException.class,
                () -> servicio.moveObject(BUCKET, KEY, DESTINO));
    }

    @Test
    void debeRechazarMovimientoSinPermisos() {

        S3Exception error = errorS3(403);

        when(s3Client.copyObject(
                any(CopyObjectRequest.class)))
                .thenThrow(error);

        assertThrows(S3AccessDeniedException.class,
                () -> servicio.moveObject(BUCKET, KEY, DESTINO));
    }

    @Test
    void debeControlarErrorMovimiento() {

        S3Exception error = errorS3(500);

        when(s3Client.copyObject(
                any(CopyObjectRequest.class)))
                .thenThrow(error);

        assertThrows(S3OperationException.class,
                () -> servicio.moveObject(BUCKET, KEY, DESTINO));

        verify(s3Client, never()).deleteObject(
                any(DeleteObjectRequest.class));
    }

    // PRUEBAS DE ELIMINACION

    @Test
    void debeEliminarArchivo() {

        servicio.deleteObject(BUCKET, KEY);

        verify(s3Client).deleteObject(
                any(DeleteObjectRequest.class));
    }

    @Test
    void debeRechazarEliminarBucketInexistente() {

        when(s3Client.deleteObject(
                any(DeleteObjectRequest.class)))
                .thenThrow(NoSuchBucketException.builder().build());

        assertThrows(S3BucketNotFoundException.class,
                () -> servicio.deleteObject(BUCKET, KEY));
    }

    @Test
    void debeRechazarEliminarSinPermisos() {

        S3Exception error = errorS3(403);

        when(s3Client.deleteObject(
                any(DeleteObjectRequest.class)))
                .thenThrow(error);

        assertThrows(S3AccessDeniedException.class,
                () -> servicio.deleteObject(BUCKET, KEY));
    }

    @Test
    void debeControlarErrorEliminarArchivo() {

        S3Exception error = errorS3(500);

        when(s3Client.deleteObject(
                any(DeleteObjectRequest.class)))
                .thenThrow(error);

        assertThrows(S3OperationException.class,
                () -> servicio.deleteObject(BUCKET, KEY));
    }

    // VERIFICAR DATOS DE SUBIDA

    @Test
    void debeEnviarDatosCorrectosDelTicket() {

        servicio.subirTicketPdf(BUCKET, KEY, contenido);

        verify(s3Client).putObject(
                argThat((PutObjectRequest solicitud) ->
                        BUCKET.equals(solicitud.bucket())
                        && KEY.equals(solicitud.key())
                        && "application/pdf".equals(
                                solicitud.contentType())
                        && Long.valueOf(3L).equals(
                                solicitud.contentLength())),
                any(RequestBody.class));
    }

    // METODOS AUXILIARES

    private MockMultipartFile archivoValido() {

        return new MockMultipartFile(
                "file",
                "ticket.pdf",
                "application/pdf",
                contenido);
    }

    private S3Exception errorS3(int codigo) {

        S3Exception.Builder builder = S3Exception.builder();

        builder.statusCode(codigo);
        builder.message("Error simulado de AWS");

        return (S3Exception) builder.build();
    }
}
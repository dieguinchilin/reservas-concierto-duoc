package cl.duoc.ejemplo.ms.administracion.archivos.controller;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import cl.duoc.ejemplo.ms.administracion.archivos.dto.S3ObjectDto;
import cl.duoc.ejemplo.ms.administracion.archivos.service.AwsS3Service;
import cl.duoc.ejemplo.ms.administracion.archivos.service.EfsService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AwsS3ControllerTest {

    private AwsS3Service awsS3Service;
    private EfsService efsService;
    private AwsS3Controller controller;

    private static final String BUCKET = "bucket-prueba";
    private static final String KEY = "tickets/ticket.pdf";

    @BeforeEach
    void setUp() {

        awsS3Service = mock(AwsS3Service.class);
        efsService = mock(EfsService.class);

        controller = new AwsS3Controller(
                awsS3Service, efsService);
    }

    // LISTAR OBJETOS
    @Test
    void debeListarObjetos() {

        S3ObjectDto objeto = mock(S3ObjectDto.class);

        List<S3ObjectDto> objetos = List.of(objeto);

        when(awsS3Service.listObjects(BUCKET))
                .thenReturn(objetos);

        ResponseEntity<List<S3ObjectDto>> respuesta =
                controller.listObjects(BUCKET);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertEquals(objetos, respuesta.getBody());

        verify(awsS3Service).listObjects(BUCKET);
    }

    // LISTAR BUCKET VACIO
    @Test
    void debeListarBucketVacio() {

        when(awsS3Service.listObjects(BUCKET))
                .thenReturn(List.of());

        ResponseEntity<List<S3ObjectDto>> respuesta =
                controller.listObjects(BUCKET);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertNotNull(respuesta.getBody());

        assertTrue(respuesta.getBody().isEmpty());
    }

    // DESCARGAR ARCHIVO
    @Test
    void debeDescargarObjeto() {

        byte[] contenido = {1, 2, 3, 4};

        when(awsS3Service.downloadAsBytes(BUCKET, KEY))
                .thenReturn(contenido);

        ResponseEntity<byte[]> respuesta =
                controller.downloadObject(BUCKET, KEY);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        assertArrayEquals(contenido,
                respuesta.getBody());

        assertEquals(
                "attachment; filename=\"" + KEY + "\"",
                respuesta.getHeaders().getFirst(
                        HttpHeaders.CONTENT_DISPOSITION));

        verify(awsS3Service)
                .downloadAsBytes(BUCKET, KEY);
    }

    // SUBIR ARCHIVO CORRECTAMENTE
    @Test
    void debeSubirObjetoCorrectamente() throws Exception {

        MockMultipartFile archivo = crearArchivo();

        ResponseEntity<Void> respuesta =
                controller.uploadObject(
                        BUCKET, KEY, archivo);

        assertEquals(HttpStatus.CREATED,
                respuesta.getStatusCode());

        verify(efsService)
                .saveToEfs(KEY, archivo);

        verify(awsS3Service)
                .upload(BUCKET, KEY, archivo);
    }

    // ERROR AL GUARDAR EN EFS
    @Test
    void debeControlarErrorEnEfs() throws Exception {

        MockMultipartFile archivo = crearArchivo();

        doThrow(new RuntimeException("Error EFS"))
                .when(efsService)
                .saveToEfs(KEY, archivo);

        ResponseEntity<Void> respuesta =
                controller.uploadObject(
                        BUCKET, KEY, archivo);

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                respuesta.getStatusCode());

        verifyNoInteractions(awsS3Service);
    }

    // ERROR AL SUBIR A S3
    @Test
    void debeControlarErrorEnS3() throws Exception {

        MockMultipartFile archivo = crearArchivo();

        doThrow(new RuntimeException("Error S3"))
                .when(awsS3Service)
                .upload(BUCKET, KEY, archivo);

        ResponseEntity<Void> respuesta =
                controller.uploadObject(
                        BUCKET, KEY, archivo);

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                respuesta.getStatusCode());

        verify(efsService)
                .saveToEfs(KEY, archivo);

        verify(awsS3Service)
                .upload(BUCKET, KEY, archivo);
    }

    // MOVER ARCHIVO
    @Test
    void debeMoverObjeto() {

        String destino = "tickets/nuevo-ticket.pdf";

        ResponseEntity<Void> respuesta =
                controller.moveObject(
                        BUCKET, KEY, destino);

        assertEquals(HttpStatus.OK,
                respuesta.getStatusCode());

        verify(awsS3Service)
                .moveObject(BUCKET, KEY, destino);
    }

    // ELIMINAR ARCHIVO
    @Test
    void debeEliminarObjeto() {

        ResponseEntity<Void> respuesta =
                controller.deleteObject(BUCKET, KEY);

        assertEquals(HttpStatus.NO_CONTENT,
                respuesta.getStatusCode());

        verify(awsS3Service)
                .deleteObject(BUCKET, KEY);
    }

    // ARCHIVO DE PRUEBA
    private MockMultipartFile crearArchivo() {

        return new MockMultipartFile(
                "file",
                "ticket.pdf",
                "application/pdf",
                new byte[]{1, 2, 3, 4});
    }
}
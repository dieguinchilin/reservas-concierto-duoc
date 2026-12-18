-- EFT Semana 9 - Cloud Native
-- Datos de ejemplo y consultas de verificacion

-- Crear evento de ejemplo
INSERT INTO EVENTOS (NOMBRE, FECHA, PRECIO, DISPONIBLE)
VALUES (
    'Concierto de Rock 2026',
    TIMESTAMP '2026-12-28 20:00:00',
    25000,
    1
);

COMMIT;

-- Consultar todos los eventos
SELECT * FROM EVENTOS;

-- Consultar eventos disponibles
SELECT * FROM EVENTOS
WHERE DISPONIBLE = 1;

-- Consultar tickets almacenados
SELECT * FROM TICKETS_ASINCRONOS;

-- Consultar tickets procesados
SELECT * FROM TICKETS_ASINCRONOS
WHERE ESTADO = 'PROCESADO';

-- Verificar rutas de almacenamiento S3
SELECT ID, NOMBRE_EVENTO, ESTADO, RUTA_S3
FROM TICKETS_ASINCRONOS;

-- Total de entradas por evento
SELECT NOMBRE_EVENTO,
       SUM(CANTIDAD_ENTRADAS) AS TOTAL_ENTRADAS
FROM TICKETS_ASINCRONOS
WHERE ESTADO = 'PROCESADO'
GROUP BY NOMBRE_EVENTO;
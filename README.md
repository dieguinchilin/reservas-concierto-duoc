# Sistema de Reservas de Eventos - Cloud Native

## Evaluación Final Transversal - Semana 9

- Institución: Duoc UC
- Estudiante: Diego Covarrubias Candia
- Asignatura: Cloud Native
- Proyecto: Plataforma de venta de entradas para eventos

## 1. Descripción del proyecto

El proyecto consiste en una plataforma de reservas y venta de entradas para eventos, desarrollada mediante una arquitectura de microservicios independientes e integrada con servicios en la nube.

El sistema permite consultar eventos disponibles, registrar eventos, seleccionar entradas, calcular el precio total, confirmar compras, generar tickets PDF y procesar reservas mediante mensajería asíncrona.

## 2. Tecnologías utilizadas

- Java 21.
- Spring Boot.
- Spring Security.
- Maven.
- Oracle Autonomous Database.
- Microsoft Azure AD B2C.
- AWS API Gateway.
- AWS EC2.
- AWS S3.
- AWS EFS.
- RabbitMQ.
- Docker y Docker Hub.
- GitHub Actions.
- HTML, CSS y JavaScript.
- Postman.

## 3. Arquitectura de microservicios

El sistema cuenta con tres microservicios independientes:

| Microservicio | Puerto | Responsabilidad |
|---|---|---|
| Reservas y productor | 8080 | Eventos, compras, generación de PDF y publicación de mensajes |
| BFF Reservas | 8081 | Orquestación de solicitudes del frontend |
| Consumidor de tickets | 8082 | Procesamiento de mensajes y persistencia en Oracle |

Cada microservicio dispone de su propia configuración, proceso de ejecución e imagen Docker.

RabbitMQ funciona en un contenedor independiente.

## 4. Estructura del repositorio

- src/: microservicio principal y productor.
- bff-reservas/: microservicio BFF.
- consumidor-tickets/: consumidor independiente.
- frontend/: interfaz de usuario.
- sql/: scripts de base de datos Oracle.
- .github/workflows/: pipeline CI/CD.
- Dockerfile: construcción de la imagen principal.

## 5. Funcionalidades

- Autenticación de usuarios.
- Autorización mediante roles.
- Consulta de eventos disponibles.
- Registro de nuevos eventos por administradores.
- Selección de cantidad de entradas.
- Cálculo del precio unitario y total.
- Confirmación de compras.
- Generación de tickets PDF.
- Almacenamiento en AWS EFS y S3.
- Procesamiento asíncrono de reservas.
- Persistencia de tickets en Oracle.
- Descarga de tickets.

## 6. Identidad y seguridad - IDaaS

Se utiliza Microsoft Azure AD B2C como proveedor de identidad.

Configuración general:

1. Registrar las aplicaciones cliente y API.
2. Configurar el flujo de autenticación de usuarios.
3. Registrar las URI de redirección.
4. Configurar los permisos y scopes de acceso.
5. Obtener tokens de acceso JWT.
6. Validar los tokens mediante Spring Security.
7. Aplicar restricciones según los roles CLIENTE y ADMINISTRADOR.
8. Configurar el autorizador JWT en AWS API Gateway.

Los usuarios deben presentar un token válido para acceder a los recursos protegidos.

Las credenciales y secretos se administran fuera del código fuente.

## 7. API Manager - AWS API Gateway

URL base:

https://i6k6rn2mxd.execute-api.us-east-1.amazonaws.com

Principales endpoints del BFF:

| Método | Endpoint | Funcionalidad |
|---|---|---|
| GET | /api/bff/eventos | Consultar eventos |
| POST | /api/bff/eventos | Registrar eventos |
| GET | /api/bff/compras/resumen | Calcular resumen de compra |
| POST | /api/bff/compras/confirmar | Confirmar compra |
| POST | /api/bff/tickets/consumir | Procesar tickets pendientes |

Configuración:

1. Crear una HTTP API en AWS API Gateway.
2. Registrar las rutas con sus respectivos métodos HTTP.
3. Configurar las integraciones HTTP hacia el BFF.
4. Crear el autorizador JWT de Azure AD B2C.
5. Asociar el autorizador a las rutas protegidas.
6. Configurar CORS para la comunicación con el frontend.
7. Utilizar la etapa $default.
8. Validar las solicitudes mediante Postman.

La dirección IP pública de EC2 puede cambiar cuando se reinicia el laboratorio AWS Academy. En ese caso, se deben actualizar las integraciones y la configuración SSH del pipeline.

## 8. Mensajería asíncrona - RabbitMQ

Se utilizan dos colas durables:

- tickets.pendientes
- tickets.errores

Flujo de procesamiento:

1. El cliente confirma una compra.
2. El productor publica el mensaje en tickets.pendientes.
3. El consumidor independiente recibe el mensaje.
4. Se validan los datos del ticket.
5. Se guarda el registro en Oracle.
6. Se confirma el procesamiento mediante ACK.

Si el mensaje contiene datos inválidos:

1. El consumidor rechaza el mensaje mediante NACK.
2. RabbitMQ utiliza el Dead Letter Exchange tickets.dlx.
3. El mensaje se deriva automáticamente a tickets.errores.

El productor y el consumidor no publican directamente los mensajes fallidos en la cola de errores.

## 9. Almacenamiento en la nube

### AWS EFS

Los tickets PDF se almacenan en un sistema de archivos persistente montado en la instancia EC2.

Ruta de montaje:

/mnt/efs/fs1

### AWS S3

Bucket:

reservas-concierto-duoc-2026-dcc

Los archivos se organizan mediante prefijos asociados a cada evento.

Ejemplo:

tickets/concierto-de-rock-2026/ticket-UUID.pdf

Esta organización facilita la administración y recuperación de los documentos.

## 10. Base de datos Oracle

Se utiliza Oracle Autonomous Database para almacenar los datos del sistema.

Nombre de la base de datos: RESERVASDB.

La conexión se realiza mediante Oracle JDBC y Wallet.

Las tablas incluyen información de eventos y tickets procesados.

Los scripts SQL se incorporan en la carpeta sql.

Las contraseñas y los archivos Wallet no deben publicarse en GitHub.

## 11. Integración y despliegue continuo

El pipeline se encuentra en:

.github/workflows/ci-cd.yml

Rama de trabajo:

semana9-eft

El flujo automatizado contempla:

1. Obtener el código fuente desde GitHub.
2. Compilar los microservicios Java.
3. Ejecutar las validaciones configuradas.
4. Construir las imágenes Docker.
5. Publicar las imágenes en Docker Hub.
6. Identificar las imágenes mediante el commit de Git.
7. Conectarse de forma segura a AWS EC2.
8. Ejecutar el script de despliegue.
9. Actualizar los contenedores.

El pipeline EFT Semana 9 - Pipeline CI CD AWS #1 finalizó exitosamente en 4 minutos y 2 segundos.

Las etapas de compilación, publicación y despliegue finalizaron correctamente.

## 12. Pruebas y evidencias

Se realizaron pruebas mediante Postman y la terminal de AWS EC2.

Resultados obtenidos:

| Prueba | Resultado |
|---|---|
| Consulta de eventos | HTTP 200 OK |
| Resumen de compra | HTTP 200 OK |
| Confirmación de compra | HTTP 201 Created |
| Consumo de ticket | HTTP 200 OK |
| Solicitud sin autenticación | HTTP 401 Unauthorized |
| Acceso sin permisos | HTTP 403 Forbidden |
| Generación de PDF | Correcta |
| Almacenamiento en S3 | Correcto |
| Almacenamiento en EFS | Correcto |
| Confirmación ACK | Correcta |
| Rechazo NACK | Correcto |
| Derivación a DLQ | Verificada |
| Pipeline CI/CD | Exitoso |

La persistencia en Oracle está respaldada por los registros del consumidor que indican ACK confirmado y ticket guardado en Oracle.

Durante la revisión final, Oracle Database Actions presentó errores HTTP 571 y 500, lo que impidió realizar una nueva consulta SQL directa desde el navegador.

## 13. Mejoras respecto de la evaluación anterior

- Separación del productor y consumidor en microservicios independientes.
- Despliegue en contenedores Docker independientes.
- Implementación de ACK y NACK.
- Derivación automática de mensajes mediante Dead Letter Exchange.
- Registro individual de rutas principales en API Gateway.
- Incorporación de autorización JWT.
- Organización de archivos S3 por evento.
- Automatización del despliegue mediante GitHub Actions.
- Incorporación de una interfaz frontend.

## 14. Repositorio del proyecto

https://github.com/dieguinchilin/reservas-concierto-duoc/tree/semana9-eft

## 15. Conclusión

El proyecto integra microservicios, autenticación mediante un proveedor de identidad, administración de APIs, mensajería asíncrona, almacenamiento en la nube, persistencia de datos y despliegue automatizado.

La solución permite demostrar la aplicación práctica de los principales conceptos de arquitectura Cloud Native desarrollados durante la asignatura.
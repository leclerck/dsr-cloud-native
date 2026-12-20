# ms-administracion-archivos

Microservicio Spring Boot 3 (Java 21) para la generación, administración y descarga de tickets en PDF (almacenados en AWS S3 y EFS), con persistencia en Oracle Autonomous Database y publicación de eventos en RabbitMQ.

## Cómo funciona
1. Genera o recibe tickets en PDF, los guarda en S3 (`aws.s3.bucket`) y EFS (`efs.path`) bajo la ruta `{eventId}/{userNameSanitizado}/{ticketId}.pdf`, y persiste usuario, reserva y ticket en Oracle (`APP_USER`, `RESERVATION`, `TICKET`).
2. Cada vez que se crea un ticket, publica un evento JSON en `ticket.exchange` (`ticket.created` → `ticket.created.queue`, con DLQ `ticket.created.dlq` vía `ticket.dlx`) para ser consumido por `ms-consumidor-tickets`.

## Endpoints
Todos los endpoints, excepto `/actuator/health`, requieren un JWT válido de Microsoft Entra ID (`Authorization: Bearer <token>`).

### Tickets (`/tickets`)
| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/tickets` | Genera uno o más tickets en PDF, los guarda en S3/EFS y Oracle, y publica evento en RabbitMQ |
| `POST` | `/tickets/upload` | Sube un PDF existente y lo registra en S3/EFS y Oracle |
| `GET` | `/tickets/{eventId}/{userName}/{ticketId}` | Descarga un ticket en PDF |
| `GET` | `/tickets/event/{eventId}` | Descarga en ZIP todos los tickets de un evento |
| `GET` | `/tickets/event/{eventId}/user/{userName}` | Descarga en ZIP los tickets de un usuario en un evento |
| `PUT` | `/tickets` | Actualiza un ticket existente |
| `DELETE` | `/tickets/{eventId}/{userName}/{ticketId}` | Elimina un ticket de S3/EFS y Oracle |
| `GET` | `/tickets/stats` | Resumen de estadísticas por evento |
| `GET` | `/tickets/stats/{eventId}` | Estadísticas de un evento específico |

### S3 (`/s3`) y salud
| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/s3/{bucket}/objects` | Lista los objetos de un bucket S3 |
| `GET` | `/s3/{bucket}/object?key=...` | Descarga un objeto de S3 |
| `POST` | `/s3/{bucket}/object?key=...` | Sube un archivo a S3 y EFS |
| `POST` | `/s3/{bucket}/move?sourceKey=...&destKey=...` | Mueve un objeto dentro del mismo bucket |
| `DELETE` | `/s3/{bucket}/object?key=...` | Elimina un objeto de S3 |
| `GET` | `/actuator/health` | Health check (público) |

## Requisitos previos
- Java 21
- Credenciales de AWS con acceso al bucket S3 configurado (`cdy2204-s2-ef2`)
- RabbitMQ
- Oracle Autonomous Database con wallet y las tablas creadas a partir de `src/main/resources/db/oracle-schema.sql`

## Variables de entorno
| Variable | Valor por defecto | Descripción |
|---|---|---|
| `TNS_ADMIN` | *(obligatoria)* | Ruta al directorio del wallet de Oracle ya descomprimido |
| `ORACLE_USER` | `ADMIN` | Usuario de la base de datos Oracle |
| `ORACLE_PASSWORD` | *(obligatoria)* | Contraseña de la base de datos Oracle |
| `AWS_ACCESS_KEY_ID` | *(obligatoria)* | Access Key de AWS |
| `AWS_SECRET_ACCESS_KEY` | *(obligatoria)* | Secret Key de AWS |
| `AWS_SESSION_TOKEN` | *(opcional)* | Token de sesión temporal (ej. AWS Academy) |
| `AWS_REGION` | `us-east-1` | Región de AWS |
| `RABBITMQ_HOST` | `localhost` | Host de RabbitMQ (`rabbitmq` en la red Docker `app-net`) |
| `RABBITMQ_PORT` | `5672` | Puerto AMQP de RabbitMQ |
| `RABBITMQ_USER` | `guest` | Usuario de RabbitMQ |
| `RABBITMQ_PASSWORD` | `guest` | Contraseña de RabbitMQ |

## Ejecución local y pruebas
```bash
# Ejecutar las pruebas unitarias
./mvnw clean test

# Ejecutar localmente (puerto 8080)
./mvnw spring-boot:run
```

## Despliegue con Docker y EC2
`.github/workflows/main.yml` construye y sube `${DOCKERHUB_USERNAME}/my-app:latest`, asegura la red Docker `app-net` y el contenedor `rabbitmq`, y despliega `my-app` en EC2 en el puerto `8080`.

Secretos de GitHub requeridos: `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `EC2_SSH_KEY`, `USER_SERVER`, `EC2_HOST`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`, `ORACLE_USER`, `ORACLE_PASSWORD`, y opcionalmente `RABBITMQ_USER`, `RABBITMQ_PASSWORD`.

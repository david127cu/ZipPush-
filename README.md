# ZipPush

Aplicación Android que sincroniza un repositorio de GitHub con el contenido de un archivo ZIP, sin necesidad de un ordenador. Cada actualización se publica como un commit nuevo y conserva el historial.

## Características

- Recuerda repositorio, rama, token y correo de cada proyecto.
- Cifra esos datos con Android Keystore.
- Refleja archivos nuevos, modificados y eliminados.
- Permite ver el token y alternar entre tema claro, oscuro y neon.
- Ajustes con la lista de ZIPs recordados: selecciona uno y edita sus datos.
- Pide confirmación antes de publicar y nunca fuerza el push.

## Requisitos

- Android 8.0 o superior y conexión a internet.
- Un repositorio en GitHub.
- Un token *fine-grained* limitado a ese repositorio, con permiso **Contents: Read and write** (y **Workflows** si el proyecto incluye workflows).

## Uso

1. Pulsa **Elegir ZIP**.
2. La primera vez, indica la URL HTTPS del repositorio, la rama, el token y el correo del commit.
3. Escribe el mensaje del commit y pulsa **Subir a GitHub**.
4. Revisa el destino y confirma.

> **Importante:** la rama queda igual que el ZIP. Los archivos que no estén en él se eliminan.
> Si todo el contenido del ZIP está dentro de una sola carpeta, la aplicación quita esa carpeta raíz automáticamente; si el contenido está suelto en la raíz, se sube tal cual.

## Identificación de proyectos

El proyecto se reconoce por el nombre del ZIP, sin versión ni sufijos: `miapp-v1.2.zip`, `miapp (1).zip` y `miapp-main.zip` corresponden a `miapp`. Para cambiar sus datos, edítalos y pulsa **Guardar datos**.

## Resolución de problemas

| Mensaje | Qué revisar |
|---|---|
| `not authorized` | Vigencia y permisos del token |
| La rama no existe | Nombre de la rama |
| `REJECTED_...` | Protección de la rama o cambios remotos |
| `Sin cambios que subir` | El ZIP coincide con el repositorio |

## Firma y seguridad

El proyecto incluye su clave de firma (`zippush.keystore`) y el certificado público (`zippush-cert.pem`). Si el repositorio es público, cualquiera puede firmar con esa clave: instala solo APK compilados por ti.

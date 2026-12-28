# Rostros

App Android de **reconocimiento facial 100% local**: registras a una persona con su nombre (y un contacto opcional que ella misma escribe) y, al volver a aparecer frente a la cámara, la app dice quién es.

**No busca en Facebook, Google ni ninguna red social.** Solo compara con las personas que tú registraste con su consentimiento. Nada sale del teléfono.

## Cómo funciona
1. **ML Kit Face Detection** detecta y localiza los ojos.
2. Alinea el rostro a 112×112.
3. **MobileFaceNet** (`mobile_face_net.tflite`, 128 dimensiones) genera un vector numérico.
4. Guardamos **solo ese vector** en Room (nunca una foto).
5. Al reconocer, comparamos por similitud de coseno (umbral 0.42). Si nadie coincide → «Desconocido».

Modelo verificado por SHA-256: `b67366e085ec9f6c2afb05c10397a46edeb823367abaec77f64f5ce946ac2847`

## Pantallas
- **Registrar:** captura un rostro + nombre + contacto opcional.
- **Reconocer:** cámara en vivo con el nombre de la persona registrada.
- **Personas:** lista y botón «Borrar todas».

## Permisos
| Permiso | Uso |
|---|---|
| `CAMERA` | Registrar y reconocer rostros en vivo. No se guardan fotos ni se envían a internet. |

No pide `INTERNET`.

## Privacidad y consentimiento
Los rostros son **datos biométricos sensibles** (Ley 1581 de 2012). Registra únicamente a personas que den su consentimiento. Ver [política de privacidad](play/privacy-policy.html).

Contacto: **henrygiraldo70@hotmail.com**

## Compilar
```bash
./gradlew assembleRelease
```
APK firmado en `app/build/outputs/apk/release/app-release.apk`.

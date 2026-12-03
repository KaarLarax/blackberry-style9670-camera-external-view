# Cómo contribuir

**Español** · [English](CONTRIBUTING.en.md)

¡Gracias por el interés! Es un proyecto pequeño de aprendizaje; toda ayuda cuenta.

## Qué es útil

- **Probar en otro 9670** u otra versión de OS 6 y contar qué pasó. Adjunta las líneas `C9670` de `scripts/install.sh eventlog`.
- **Mejoras a la app** que usen solo APIs públicas.
- **Investigación**: cualquier vía **sin firma** hacia el visor en vivo o la pantalla externa.
- **Documentación**: correcciones, pasos que faltan, traducciones.

## Reglas

1. **Nada de RIM en el repo**: ni SDK, ni `.cod` del sistema, ni jars del JDE. `.gitignore` ya los excluye.
2. **Nada de APIs firmadas**: si `scripts/build.sh` genera un `.csl`, el cambio no sirve en un teléfono real.
3. **Respeta Java ME (CLDC 1.1)**: sin genéricos, *autoboxing* ni `for-each`. Ver [docs/GUIA_DESARROLLO.md](docs/GUIA_DESARROLLO.md).
4. **No subas registros completos del teléfono**: pueden traer el PIN, contactos o redes. Filtra solo las líneas de la app.
5. **Pruébalo en un teléfono real** si puedes, y di en el PR si lo probaste o no.

## Flujo

1. Haz un *fork* y una rama: `git checkout -b mejora/descripcion-corta`.
2. Compila con `scripts/build.sh`.
3. Abre un *pull request* que explique qué cambia, por qué y cómo lo probaste.

Para reportar un problema, usa las plantillas de *issues*.

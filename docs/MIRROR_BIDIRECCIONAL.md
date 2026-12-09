# Mirror bidireccional GitHub <-> GitLab

Este repositorio está preparado para funcionar con mirror en **GitHub** y **GitLab**.

## 1) GitHub -> GitLab (automático por GitHub Actions)

El workflow `.github/workflows/mirror-gitlab.yml` empuja todas las ramas y tags a GitLab en cada `push`.

### Configuración requerida en GitHub
En el repositorio de GitHub, crear estos **Secrets** (Settings -> Secrets and variables -> Actions):

- `GITLAB_TOKEN`: token de acceso personal de GitLab con permiso `write_repository`.
- `GITLAB_REPO`: ruta del repo en GitLab, por ejemplo `bender_5000/directorio-contactos-comunidad-madrid`.

Con eso, cada push a GitHub se replica automáticamente en GitLab.

## 2) GitLab -> GitHub (mirror/pull o push automático)

Hay dos opciones; usa la que esté disponible en tu plan/configuración de GitLab:

### Opción A (recomendada si está disponible): Pull mirror en GitLab
En GitLab: Settings -> Repository -> Mirroring repositories.
- Configura un mirror que **tire (pull)** desde GitHub o que **empuje (push)** hacia GitHub según la dirección deseada.
- Para bidireccional real, la opción más robusta es:
  - GitHub Actions: push GitHub -> GitLab (ya incluido).
  - GitLab Pull mirror: pull GitHub -> GitLab (o Push mirror GitLab -> GitHub con token de GitHub).

### Opción B: Push mirror GitLab -> GitHub
En GitLab: Settings -> Repository -> Mirroring repositories.
- URL: `https://github.com/BENDER35/directorio-contactos-comunidad-madrid.git`
- Usuario: tu usuario de GitHub
- Contraseña/token: GitHub PAT con permiso `repo`

### Opción C: Script manual/local (fallback)
```bash
# añadir remotos (una vez)
git remote add github https://github.com/BENDER35/directorio-contactos-comunidad-madrid.git
git remote add gitlab https://gitlab.com/BENDER_5000/directorio-contactos-comunidad-madrid.git

# sincronizar manualmente
git fetch github --prune
git fetch gitlab --prune
git push github --all && git push github --tags
git push gitlab --all && git push gitlab --tags
```

## Verificación
- Hacer un commit en GitHub y comprobar que aparece en GitLab.
- Hacer un commit en GitLab y comprobar que aparece en GitHub (si se configuró la opción B/A inversa).
- Comprobar que ramas y tags coinciden:
  ```bash
  git ls-remote --heads github
  git ls-remote --heads gitlab
  ```

# Android release signing

The personal update channel uses a single permanent JKS signing key. Do not install CI debug builds or unsigned release builds as the long-term app.

## GitHub Actions secrets

Add these four repository secrets under **Settings → Secrets and variables → Actions**:

- `ANDROID_KEYSTORE_BASE64`: one-line Base64 encoding of `omepikya-release.jks`.
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password.
- `ANDROID_KEY_ALIAS`: `omepikya-release`.
- `ANDROID_KEY_PASSWORD`: the key password.

The workflow decodes the keystore to the runner's temporary directory, validates it with `keytool`, and passes it to Gradle. When all secrets are present, CI uploads `omepikya-command-center-release-signed`. Otherwise it explicitly labels the release artifact unsigned.

## Key handling

- Never commit a JKS, Base64 keystore value, or passwords to the repository.
- Keep at least two secure backups of the JKS and passwords outside GitHub.
- Do not reuse the historical key described as exposed in the old signing notes.
- The first app installation signed by the new key requires a one-time replacement if a differently signed copy is installed already. Later releases using this same key update in place.

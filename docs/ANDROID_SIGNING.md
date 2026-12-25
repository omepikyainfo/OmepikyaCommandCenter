# Android app signing

## Signing status

The previously installed APK was signed with a different certificate from the recent CI APKs. A keystore is not present in the current repository tree or the reachable commit snapshots inspected during the signing investigation. The older signing notes describe a key as exposed in source control, so do not reuse it as a permanent release key.

A new private JKS release keystore has been prepared outside the repository. Never commit it, its Base64 representation, or its passwords.

## Configure GitHub Actions

In **Settings → Secrets and variables → Actions**, add these repository secrets:

- `ANDROID_KEYSTORE_BASE64`: the complete one-line Base64 value of the new `omepikya-release.jks`.
- `ANDROID_KEYSTORE_PASSWORD`: the JKS store password.
- `ANDROID_KEY_ALIAS`: `omepikya-release`.
- `ANDROID_KEY_PASSWORD`: the private-key password.

The Android workflow validates the keystore and signs the **release** APK only when these four values are provided. Without them, CI deliberately uploads an unsigned release APK. Debug builds use Android's temporary CI debug key and are not the update channel for the installed app.

## First installation with the new key

Android does not allow a package to update in place when its signing certificate changes. The first installation signed with the new permanent key therefore requires removing the existing differently signed app once. Export or back up app data where possible before doing this; Android backup restoration is not guaranteed.

After that one-time replacement, every future release signed with this same JKS can update the installed app normally.

## Backups and security

Keep at least two secure backups of the JKS and its passwords outside GitHub source control. Restrict access to the Actions secrets. Losing the key will prevent future in-place updates.

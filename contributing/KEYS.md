# Release keys

Two credentials are used to publish releases. Both live as secrets in the `release` environment on GitHub.

| Credential | Secrets | Expires |
|---|---|---|
| GPG signing key `259C0EB57D953D970AE85AC2DDCDC2E4A2494F82` | `GPG_PRIVATE_KEY`, `GPG_PASSPHRASE` | 2028-12-06 |
| Central Portal user token | `CENTRAL_USERNAME`, `CENTRAL_TOKEN` | As chosen when generated |

The GPG secret key and its revocation certificate are only kept on the offline backup (`/Volumes/GPG-BACKUP` below),
not on any computer.

```sh
FPR=259C0EB57D953D970AE85AC2DDCDC2E4A2494F82
REPO=johanblumenberg/detekt-rules-checkedexp
```

## Extending the GPG key before it expires

Extending keeps the same fingerprint, so the README and existing signatures stay valid.

```sh
gpg --import /Volumes/GPG-BACKUP/release-key-secret.asc
gpg --quick-set-expire $FPR 2y

# Update the backup, the keyserver and GitHub
gpg --armor --export-secret-keys $FPR > /Volumes/GPG-BACKUP/release-key-secret.asc
gpg --armor --export $FPR             > /Volumes/GPG-BACKUP/release-key-public.asc
gpg --keyserver hkps://keyserver.ubuntu.com --send-keys $FPR
gpg --armor --export-secret-keys $FPR | gh secret set GPG_PRIVATE_KEY --env release --repo $REPO

# Remove the secret key from the computer again
gpg --delete-secret-keys $FPR
```

Update the expiry date in this file.

## Rotating the Central Portal token

1. Generate a new token on https://central.sonatype.com/usertoken.
2. Update the secrets:
   ```sh
   gh secret set CENTRAL_USERNAME --env release --repo $REPO
   gh secret set CENTRAL_TOKEN    --env release --repo $REPO
   ```
3. Remove the old token on the same page.

## If the GPG key is leaked

1. **Stop releases:** delete the GitHub secrets.
   ```sh
   gh secret delete GPG_PRIVATE_KEY --env release --repo $REPO
   gh secret delete GPG_PASSPHRASE  --env release --repo $REPO
   ```
2. **Revoke the key.** Copy `release-key-revocation.rev` from the backup. Remove the leading `:` from its
   `-----BEGIN PGP PUBLIC KEY BLOCK-----` line, then:
   ```sh
   gpg --import release-key-revocation.rev
   gpg --keyserver hkps://keyserver.ubuntu.com --send-keys $FPR
   ```
   Also upload the revoked public key (`gpg --armor --export $FPR`) on https://keys.openpgp.org/upload.
3. **Check for rogue releases** on https://central.sonatype.com/publishing/deployments and on Maven Central.
   Published versions can't be deleted; contact central-support@sonatype.com and publish a GitHub security advisory.
4. **Create a new key** (`gpg --quick-generate-key "<name> (Maven Central release signing)" rsa4096 sign 2y`).
   Back it up together with its revocation certificate from `~/.gnupg/openpgp-revocs.d/`, publish it to the
   keyservers, set `GPG_PRIVATE_KEY` and `GPG_PASSPHRASE`, and remove it from the computer as above.
5. **Update the fingerprint** in the README and in this file.

## If the Central Portal token is leaked

1. Remove the token on https://central.sonatype.com/usertoken.
2. Check https://central.sonatype.com/publishing/deployments for deployments you didn't make, and drop them.
3. Generate a new token and update the secrets as described above.

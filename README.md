# CBOMkit

[![License](https://img.shields.io/github/license/cbomkit/cbomkit.svg)](https://opensource.org/licenses/Apache-2.0)
[![Current release](https://img.shields.io/github/release/cbomkit/cbomkit.svg)](https://github.com/cbomkit/cbomkit/releases)

CBOMkit scans source code for cryptographic assets and records them in CycloneDX Cryptography Bills of Materials (CBOMs). Use the web app to explore assets and their source locations, or use the API to store CBOMs and run quantum-safety checks.

## New Features

This fork scans with an extended detection engine: `sonar-cryptography-lib` `2.0.0-SNAPSHOT`,
built from the
[sonar-cryptography-quant-x](https://github.com/Quant-X-Security-Coding-GmbH/sonar-cryptography-quant-x)
fork with `-Psonar-cryptography-lib`. That library bundles the LGPL-licensed SonarJava 8.6 and
SonarPython 4.23 and supports Java, Python and C#; Go, which needs the SSAL-licensed SonarGo, is not
included.

### Python: PyCryptodome and PyCryptodomex
Both the `Crypto.*` and the `Cryptodome.*` packages are detected:
- **Ciphers**: AES in every `MODE_*`, DES, DES3, ARC2, ARC4, Blowfish, CAST, ChaCha20, ChaCha20-Poly1305, Salsa20, and RSA with PKCS1-OAEP or PKCS1 v1.5.
- **Hashes**: MD2, MD4, MD5, the SHA-1, SHA-2 (including truncated SHA-512/t) and SHA-3 families, SHAKE, cSHAKE, TurboSHAKE, KangarooTwelve, TupleHash, Keccak, BLAKE2b/s and RIPEMD-160.
- **MACs**: HMAC with its digest (MD5 by default), CMAC, Poly1305 and KMAC.
- **Public keys**: RSA, DSA, ECC (with its curve) and ElGamal, from `generate`, `import_key` and `construct`.
- **Signatures**: PKCS#1 v1.5, PSS, DSS and EdDSA.
- **Protocols and KDFs**: PBKDF1 and PBKDF2 (SHA-1 by default), scrypt, bcrypt with its cost, HKDF, SP 800-108 counter mode, Diffie-Hellman key agreement, HPKE and Shamir secret sharing.
- **Random**: `Crypto.Random`.

Calls on objects whose type cannot be resolved into these packages are no longer reported, which prevents false findings such as `text.split(":")`.

### Java: Spring Security Crypto
`org.springframework.security.crypto` is detected. Spring Security 7.2's defaults are applied wherever a call leaves out a parameter:
- **Password encoders**:
  - `BCryptPasswordEncoder` and `BCrypt` (bcrypt with its cost, 10 by default).
  - `Argon2PasswordEncoder` (Argon2id with memory, passes, parallelism, salt and hash length).
  - `SCryptPasswordEncoder` (scrypt with key and salt length).
  - `Pbkdf2PasswordEncoder` (PBKDF2 with HMAC-SHA-1, -256 or -512, iterations and salt).
  - `StandardPasswordEncoder`, `MessageDigestPasswordEncoder`, `LdapShaPasswordEncoder` and `Md4PasswordEncoder` (their digests).
  - `DelegatingPasswordEncoder` and `PasswordEncoderFactories` (reported as the encoder they encode with).
- **Encryptors**:
  - `Encryptors` (stronger/delux: AES-256-GCM; standard/text: AES-256-CBC).
  - `AesBytesEncryptor`, `AesGcmBytesEncryptor`, `AesCbcBytesEncryptor`, `BouncyCastleAesGcmBytesEncryptor` and `BouncyCastleAesCbcBytesEncryptor`.
  - When a password is used, each AES finding includes the PBKDF2 key derivation it relies on.
  - `RsaRawEncryptor` and `RsaSecretEncryptor` (RSA or RSA-OAEP; the secret encryptor adds its AES layer).
- **Key generators**: `KeyGenerators` and `Base64StringKeyGenerator` (SecureRandom).

To resolve these types, the scanner's classpath (`src/main/resources/java/scan/`) now ships `spring-security-crypto-7.2.0.jar` in place of 7.0.0.

### CBOM model: bcrypt and Argon2
bcrypt and Argon2 (`Argon2id`, `Argon2i`, `Argon2d`) are new key derivation functions (primitive `kdf`). Their names follow the CycloneDX algorithm patterns, e.g. `bcrypt-12` or `Argon2id-65536-3-4-16`.


## Installation

The scanner of this fork is not part of the published CBOMkit images. `make production` and
`make edge` start the upstream images from `ghcr.io/cbomkit`, which lack the detections listed
above. Build and run the backend from this repository as described below.

### Prerequisites

- JDK 21 and Maven 3.9 or later
- Git
- Docker with Docker Compose, or Podman with `podman-compose`
- About 8 GB of free memory for the backend; large repositories need up to 16 GB

### 1. Clone both repositories

The backend depends on the scanner library from the
[sonar-cryptography-quant-x](https://github.com/Quant-X-Security-Coding-GmbH/sonar-cryptography-quant-x)
fork. Clone both repositories next to each other and check out the `quant-x` branch.

```sh
git clone -b quant-x https://github.com/Quant-X-Security-Coding-GmbH/sonar-cryptography-quant-x.git
git clone -b quant-x https://github.com/Quant-X-Security-Coding-GmbH/cbomkit-quant-x.git
```

### 2. Build and install the scanner library

Run this from the root of `sonar-cryptography-quant-x`, not from a module folder and not from
`cbomkit-quant-x`.

```sh
cd sonar-cryptography-quant-x
mvn install -Psonar-cryptography-lib -pl :sonar-cryptography-lib -am
cd ..
```

This installs `com.ibm:sonar-cryptography-lib:2.0.0-SNAPSHOT` into your local Maven repository
(`~/.m2`), where the CBOMkit build picks it up. The `sonar-cryptography-lib` profile pins the
LGPL-licensed SonarJava 8.6 and SonarPython 4.23 analyzers and fails the build if other versions
are configured. Add `-DskipTests` to skip the tests.

Repeat this step whenever the `quant-x` branch of `sonar-cryptography-quant-x` changes, then
restart the backend.

### 3. Configure the database credentials

```sh
cd cbomkit-quant-x
cp .env.development.example .env.development
```

Set `DB_USERNAME` and `DB_PASSWORD` in `.env.development`. Docker Compose creates the PostgreSQL
user with these values.

### 4. Start the database and the web app

```sh
make dev-backend
```

This starts PostgreSQL on port 5432 and the web app on port 8001 in the background. The web app's
code is unchanged in this fork (only its build tooling is pinned to patched versions), so the
upstream frontend image is used. Use `make dev` to start only the
database, for example when you work with the API alone.

### 5. Start the backend

Pass the same credentials to the backend and start it in Quarkus development mode.

```sh
export CBOMKIT_DB_USERNAME=<DB_USERNAME from .env.development>
export CBOMKIT_DB_PASSWORD=<DB_PASSWORD from .env.development>
./mvnw quarkus:dev
```

The backend listens on <http://localhost:8081>; <http://localhost:8081/api> reports its status.
Open the web app at <http://localhost:8001> and start scanning as described under [Usage](#usage).

### Run the backend as a container instead

Build the backend and its image after step 2, then start it with the database and the web app.
`docker-compose.quant-x.yaml` replaces the upstream backend image with the local one.

```sh
./mvnw package -DskipTests
docker build -t cbomkit-quant-x:local -f src/main/docker/Dockerfile.jvm .
cp .env.production.example .env.production
```

Set `DB_USERNAME` and `DB_PASSWORD` in `.env.production`, then start all services.

```sh
docker compose -f docker-compose.yaml -f docker-compose.quant-x.yaml \
  --env-file .env.production --profile prod up
```

### Update to a new version

```sh
git -C sonar-cryptography-quant-x pull
git -C cbomkit-quant-x pull
```

Then repeat step 2 and restart the backend, or rebuild the image.

### Troubleshooting

| Problem | Solution |
| --- | --- |
| `Could not find the selected project in the reactor: :sonar-cryptography-lib` | Run step 2 from the root of `sonar-cryptography-quant-x`. |
| `Could not find artifact com.ibm:sonar-cryptography-lib:jar:2.0.0-SNAPSHOT` | Step 2 has not run yet on this machine. |
| Tests fail because files in `/tmp` cannot be executed (`noexec`) | Append `-DargLine="-Djava.io.tmpdir=$HOME/.cache/cbomkit-tmp"` to the Maven command. |
| `password authentication failed for user "cbomkit"` | `CBOMKIT_DB_USERNAME` and `CBOMKIT_DB_PASSWORD` do not match the database. Without them, the backend uses `cbomkit`/`cbomkit`. |
| `make dev-backend` fails because port 5432 or 8001 is already in use | Stop the local PostgreSQL server or the old containers (`docker ps`) that hold the port. |
| The web app cannot reach the backend | Make sure the backend runs on port 8081 and the web app is opened at <http://localhost:8001>. |

If you're upgrading an existing deployment, see the [database migration guide](docs/DATABASE_MIGRATIONS.md).

## Usage

### Scan a repository or package

1. In **Generate a new CBOM**, enter a Git URL such as `https://github.com/keycloak/keycloak` or a Package URL (PURL) such as `pkg:maven/io.quarkus/quarkus-core@3.18.1`. For a PURL, CBOMkit resolves the package to its source repository before scanning.
2. For a Git scan, use **Advanced options** to select a branch or limit the scan to a subfolder. For a private repository, enter a personal access token or a username and password in **Authentication**. Leave the username blank when using a token.
3. Start the scan to follow its progress and see assets as they’re detected. When the scan finishes, CBOMkit stores the generated CBOM so you can reopen it from the home page.

Git credentials are used for cloning without being logged or stored. CBOMkit deletes the temporary clone after the scan.

> [!NOTE]
> CBOMkit scans source code without building it. In Java projects, missing class files and JARs can leave symbols unresolved and reduce detection coverage. To scan with build outputs available, use the [SonarQube plugin](https://github.com/cbomkit/sonar-cryptography) or run [CBOMkit-action](https://github.com/cbomkit/cbomkit-action) after building in CI.

### Inspect, import, and export CBOMs

- **Reopen a scan.** Select an entry under **Explore previously scanned CBOMs** to open its results.
- **Open a CBOM file.** Drop a CycloneDX JSON file into **Upload a CBOM** or click to browse. To try it without running a scan, use one of the [example CBOMs](example/).
- **Inspect the results.** Use the summary charts to see the mix of cryptographic primitives and compliance results. Open an asset’s details for its properties, dependencies, and policy findings. Follow a source location when one is available.
- **Export a CBOM.** Select **Download CBOM** to save the JSON file. To add an existing CBOM to the shared inventory, use the API.

### Check quantum safety

Open a scanned or uploaded CBOM to see its overall compliance status and the findings for each asset. The default `quantum_safe` policy checks asymmetric algorithms against lists of known quantum-safe algorithm names and object identifiers (OIDs).

To write your own Rego policies or evaluate CBOMs with an external Open Policy Agent instance, see the [OPA compliance guide](docs/OPA_COMPLIANCE.md).

### Automate with the API

The REST API lets you start scans, manage the CBOM inventory, and run compliance checks from scripts or CI. The request and response details are in the [OpenAPI specification](openapi.yaml).

| Task | Endpoint |
| --- | --- |
| Start a Git or PURL scan | `POST /api/v1/scan` |
| List recent CBOMs and their project identifiers | `GET /api/v1/cbom/last/{limit}` |
| Retrieve, store, or delete a CBOM | `GET`, `POST`, or `DELETE /api/v1/cbom/{projectIdentifier}` |
| Check a stored CBOM | `GET /api/v1/compliance/check` with `policyIdentifier` and `projectIdentifier` query parameters |
| Check a CBOM file | `POST /api/v1/compliance/check` with `policyIdentifier` as a query parameter and the CBOM JSON as the body |

Start a scan from the repository root with this request.

```sh
curl --fail-with-body -X POST http://localhost:8081/api/v1/scan \
  -H 'Content-Type: application/json' \
  --data '{"scanUrl":"https://github.com/keycloak/keycloak"}'
```

The API returns `202 Accepted` while the scan runs. Once it finishes, list recent results to get the `projectIdentifier`.

```sh
curl --fail-with-body http://localhost:8081/api/v1/cbom/last/10
```

Use the identifier to retrieve the stored entry. Percent-encode any slashes in the identifier as `%2F` when it appears in the URL path. The response includes project metadata and the CBOM under `bom`.

You can also check an existing file directly.

```sh
curl --fail-with-body 'http://localhost:8081/api/v1/compliance/check?policyIdentifier=quantum_safe' \
  -H 'Content-Type: application/json' \
  --data-binary @example/keycloak-cbom.json
```

To start a scan and receive live progress and detections, connect to `ws://localhost:8081/v1/scan/{clientId}` and send the same scan request as JSON.

## Supported languages and libraries

CBOMkit scans Java, Python, and C# repositories.[^go-support]

| Language | Cryptographic Library                                                                         | Coverage |
|----------|-----------------------------------------------------------------------------------------------|----------|
| Java     | [JCA](https://docs.oracle.com/javase/8/docs/technotes/guides/security/crypto/CryptoSpec.html) | 100%     |
|          | [BouncyCastle](https://github.com/bcgit/bc-java) (*light-weight API*)                         | 100%[^1] |
| Python   | [pyca/cryptography](https://cryptography.io/en/latest/)                                       | 100%     |
| C#       | [System.Security.Cryptography](https://learn.microsoft.com/en-us/dotnet/api/system.security.cryptography) | In development[^2] |

[^1]: We only cover the BouncyCastle *light-weight API* according to [this specification](https://javadoc.io/static/org.bouncycastle/bctls-jdk14/1.80/specifications.html)
[^2]: C# support uses an [ANTLR grammar for C# 7](https://github.com/antlr/grammars-v4/tree/master/csharp). See the [Sonar Cryptography release notes](https://github.com/cbomkit/sonar-cryptography/releases/tag/1.8.0) for details on C# detection.
[^go-support]: Go scanning is excluded from the standalone library to avoid redistributing the
    SSAL-licensed SonarGo analyzer. Existing Go CBOMs remain available to view.

CBOMkit scans source code with the standalone `sonar-cryptography-lib`, built from the [sonar-cryptography-quant-x](https://github.com/Quant-X-Security-Coding-GmbH/sonar-cryptography-quant-x) fork (see [Installation](#installation)). For container images and directories, use [CBOMkit-theia](https://github.com/cbomkit/cbomkit-theia).

## Contributing and support

See the [contribution guidelines](CONTRIBUTING.md) and [code of conduct](CODE_OF_CONDUCT.md) before opening a pull request. Report bugs or request features in the [issue tracker](https://github.com/cbomkit/cbomkit/issues).

## License

[Apache License 2.0](LICENSE.txt)

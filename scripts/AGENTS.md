# Wallet Platform Development Scripts Specification

## 1. Purpose

This Python project provides modular development utilities for creating test data and exercising the Wallet Platform API.

It supports two workflows:

1. Create individual resources independently.
2. Initialize a complete test dataset by orchestrating the resource creators.

It also contains separate utilities for generating an offline payment QR and submitting a payment request through a POS terminal.

These scripts are development/test tooling. They are not the production mobile application or production terminal software.

## 2. Project structure

```text
wallet_scripts_refactored/
├── common/
│   ├── __init__.py
│   ├── api.py
│   ├── crypto.py
│   └── profile.py
├── resources/
│   ├── __init__.py
│   ├── client.py
│   ├── merchant.py
│   ├── wallet.py
│   └── terminal.py
├── payment/
│   ├── __init__.py
│   ├── generate_payment_qr.py
│   └── send_pay_request.py
├── data/
│   └── ...
├── initialize_test_data.py
├── config.py
└── pyproject.toml
```

### Responsibilities

| Module | Responsibility |
|---|---|
| `config.py` | Central configuration, API settings, data directories and key/certificate paths |
| `common/api.py` | Shared HTTP session, Basic authentication, POST requests and response ID validation |
| `common/crypto.py` | Generate client RSA key pairs and export public keys |
| `common/profile.py` | Persist resource profile JSON files |
| `resources/client.py` | Create a client, generate its key pair, call the client API and save its profile |
| `resources/merchant.py` | Create a merchant and save its profile |
| `resources/wallet.py` | Create a client's additional wallet |
| `resources/terminal.py` | Register a terminal for a merchant |
| `payment/generate_payment_qr.py` | Generate and save an encrypted, signed offline payment QR |
| `payment/send_pay_request.py` | Send a payment request using terminal mTLS and maintain a local receipt counter |
| `create_client.py` | Standalone entry point for creating one client |
| `initialize_test_data.py` | Batch orchestration entry point for the initial test dataset |

## 3. Configuration

`config.py` centralizes configuration.

| Setting | Default | Purpose |
|---|---|---|
| `API_BASE_URL` | `http://localhost:8080` | Wallet API base URL |
| `API_USERNAME` | `user` | HTTP Basic username |
| `API_PASSWORD` | `apple` | HTTP Basic password |
| `API_TIMEOUT` | `20` seconds | API request timeout |
| `DATA_DIR` | `data` | Root directory for generated resource data |
| `TERMINAL_BASE_URL` | `https://localhost:8443` | HTTPS endpoint for terminal payments |
| `TERMINAL_CERT_DIR` | `certs/terminals` | Terminal certificate/key directory |
| `SERVER_CA_CERT` | `certs/root_ca.crt` | CA certificate used to verify the backend TLS certificate |
| `BACKEND_QR_PUBLIC_KEY` | `keys/backend_qr_public.pem` | Public key used to encrypt QR payloads |
| `BACKEND_QR_KEY_ID` | `qr-2026-01` | Identifier included in the QR envelope |

API credentials and environment-specific URLs can be overridden through environment variables.

## 4. Shared API client

`WalletApi` creates a reusable `requests.Session` configured with HTTP Basic authentication and an `Accept: application/json` header.

It provides:

- `post(path, payload)`: sends a JSON POST request, applies the configured timeout, raises for unsuccessful HTTP status codes and parses the JSON response.
- `require_id(response, resource)`: extracts and validates the resource ID returned by the API.

Resource classes accept an optional `WalletApi` instance. This allows the batch orchestrator to reuse the same API session across resource creation operations.

The current API integration uses HTTP Basic authentication for the development setup.

## 5. Client creation and key storage

### 5.1 Individual client creation

Run:

```powershell
uv run python create_client.py
```

The entry point calls `ClientCreator.create(profile)`.

The client creation workflow is:

1. Generate a unique username using the configured username prefix and a random suffix.
2. Create a client-specific directory under `data/clients/`.
3. Generate an RSA-2048 key pair.
4. Save the private key as `private.pem`.
5. Save the public key as `public.pem`.
6. Export the public key as X.509 SubjectPublicKeyInfo DER and Base64-encode it for the API request.
7. Generate a random account password.
8. Send the client creation request to `POST /api/v1/clients`.
9. Read the client UUID from the API response.
10. Save the returned ID, generated credentials, profile information and API response to `profile.json`.

Example output structure:

```text
data/
└── clients/
    └── amelia_a1b2c3/
        ├── private.pem
        ├── public.pem
        └── profile.json
```

The directory name is based on the generated username. The client UUID is taken from the API response and stored in `profile.json`.

### 5.2 Client key usage

Each generated client has its own key pair.

- The private key is retained locally in that client's directory.
- The public key is sent to the backend in the client creation request.
- The backend stores the public key in the client record.
- The private key is used by the QR-generation utility to sign the payment payload.

The current implementation generates RSA-2048 keys. The public key sent to the API is Base64-encoded DER SubjectPublicKeyInfo. The saved public key file is PEM.

The current QR generator signs with RSA-PSS and SHA-256. The backend must use the matching RSA public key and verification parameters.

These are development key files, not hardware-backed mobile keys. In a real mobile application, the private key should be generated and protected by the platform's secure key storage.

## 6. Merchant creation

`MerchantCreator.create(profile)`:

1. Generates a unique username.
2. Generates a random password.
3. Builds the merchant creation request.
4. Calls `POST /api/v1/merchants`.
5. Reads the merchant UUID from the response.
6. Saves the merchant profile and generated credentials under `data/merchants/<username>/profile.json`.

The merchant profile includes business name, category, address, country, payout IBAN, settlement type and currency.

## 7. Wallet creation

`WalletCreator.create_sub_wallet(client_id, name, currency)` calls:

```http
POST /api/v1/clients/{client_id}/wallet
```

The API request contains the wallet name and currency.

The initial/main wallet is created by the backend during client creation. The batch script only creates additional wallets.

## 8. Terminal registration

`TerminalCreator.create(merchant_id, name, certificate_serial_number)` calls:

```http
POST /api/v1/merchants/{merchant_id}/terminals
```

The request contains the terminal name and certificate serial number.

The current batch initializer supplies generated placeholder serial-number strings. It does not issue real terminal certificates or generate terminal private keys. Certificate provisioning is outside the scope of this script project.

## 9. Batch test-data initialization

Run:

```powershell
uv run python initialize_test_data.py
```

The batch script orchestrates the individual resource classes.

### 9.1 Clients

Creates five clients using the predefined profiles in `CLIENT_PROFILES`.

For each client:

1. Creates the client and its local RSA key files.
2. Sends the public key to the backend.
3. Saves the returned client ID and profile.
4. Randomly creates zero, one or two additional wallets.

### 9.2 Merchants

Creates three merchants using the predefined profiles in `MERCHANT_PROFILES`.

For each merchant:

1. Creates the merchant.
2. Saves its returned ID and profile.
3. Randomly creates one, two or three terminals.

### 9.3 Result

The initial dataset contains:

- Five clients.
- Zero to ten additional client wallets.
- Three merchants.
- Three to nine registered terminals.

Each client and merchant is created through the same resource class used by the standalone workflow. The batch script coordinates these operations rather than duplicating their API or key-generation logic.

The random wallet and terminal counts can vary between executions.

## 10. Offline payment QR generation

`PaymentQrGenerator` is responsible for creating a client's offline QR.

It is initialized with:

- The client's local directory.
- The backend QR public-key file.
- The backend QR key ID.

The `generate(wallet_id, max_amount)` method:

1. Loads the client's `private.pem`.
2. Loads the backend QR public key.
3. Builds the payload containing:
   - `walletId`
   - `qrTimestamp`
   - `maxAmount`
   - `randToken`
4. Serializes the payload as deterministic JSON using sorted keys and compact separators.
5. Signs the serialized payload using RSA-PSS with SHA-256 and the client's private key.
6. Places the payload and Base64 signature into a plaintext JSON object.
7. Generates a random AES-256 key.
8. Encrypts the plaintext using AES-256-GCM with a random 12-byte nonce.
9. Encrypts the AES key using the backend RSA public key with RSA-OAEP and SHA-256.
10. Creates an envelope containing the key ID, algorithm identifier, encrypted AES key, nonce and ciphertext.
11. Serializes and Base64-encodes the envelope.
12. Saves `qr_blob.txt` and `payment_qr.png` in the client's directory.

Example client directory after QR generation:

```text
data/
└── clients/
    └── amelia_a1b2c3/
        ├── private.pem
        ├── public.pem
        ├── profile.json
        ├── qr_blob.txt
        └── payment_qr.png
```

The mobile app uses the backend public key to encrypt QR payloads. The corresponding backend private key is required to decrypt them.

The QR payload includes a generation timestamp and random token. It does not include an expiry timestamp. The backend is responsible for deciding whether a QR is still valid based on its configured validity window.

## 11. Terminal payment request

`PaymentRequestSender` sends a payment request independently of QR generation.

It is initialized with:

- Backend terminal API URL.
- Terminal UUID.
- Terminal client certificate.
- Terminal private key.
- Backend CA certificate.
- Terminal-specific local directory.

The `send(qr_blob, order_amount, vat_rate)` method:

1. Reads and increments the terminal's local receipt counter.
2. Generates a receipt number in the form `R-00000001`.
3. Adds the current UTC timestamp.
4. Builds the payment request.
5. Sends the request to:

```http
POST /api/v1/terminals/{terminal_id}/pay
```

6. Uses the terminal certificate and private key for client TLS authentication.
7. Uses the configured CA certificate to verify the backend TLS certificate.
8. Returns the JSON response.

The receipt counter is stored in:

```text
certs/terminals/<terminal_id>/receipt_counter.txt
```

The current `main()` in `send_pay_request.py` contains placeholder terminal/client values that must be configured before running it directly.

## 12. Dependencies and execution

The project uses `uv` and declares dependencies in `pyproject.toml`.

Install/synchronize dependencies:

```powershell
uv sync
```

Run an individual client creation:

```powershell
uv run python create_client.py
```

Run batch initialization:

```powershell
uv run python initialize_test_data.py
```

Payment QR generation and payment submission are separate class-based operations. They can be invoked from other scripts or configured through their respective module entry points.

## 13. Data and security handling

The `data/` directory contains development credentials and generated client private keys. It must not be committed to source control.

The project `.gitignore` excludes generated data.

The generated private keys are currently written as unencrypted PEM files for local development convenience. Anyone who can read these files can sign payloads as the corresponding test client. Protect the directory with appropriate filesystem permissions and do not reuse these keys in production.

The generated client passwords are saved in `profile.json` to support development testing. These files also contain personal test data and must be treated as sensitive.

The backend QR private key is not generated by this project. This project only loads the backend QR public key for QR encryption. The corresponding private key must be managed separately by the backend deployment.

Terminal certificate and private-key files are also supplied externally. The batch script registers terminal serial-number values but does not provision certificates.

## 14. Scope boundaries

This project currently implements development workflows for:

- Creating clients and their local signing key pairs.
- Creating merchants.
- Creating additional client wallets.
- Registering terminals.
- Generating encrypted offline payment QR codes.
- Sending terminal payment requests over mTLS.

It does not implement:

- Production mobile secure hardware key generation.
- Backend QR private-key generation, storage or rotation.
- Terminal certificate issuance or revocation.
- Real terminal certificate provisioning during batch initialization.
- QR decryption or signature verification in Java.
- Payment ledger processing or backend payment validation.
- Production-grade secrets management or encrypted local key storage.

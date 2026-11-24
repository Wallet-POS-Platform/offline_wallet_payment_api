# Wallet Platform Test Scripts — LLM Instructions

Build and maintain a small, modular Python project for exercising the Wallet Platform backend during development. These scripts are test tooling, not production mobile or POS applications.

For detailed behavior, API paths, payloads, configuration, security boundaries, and current implementation details, read [AGENTS.md](./scripts/AGENTS.md) before changing the project.

## Implementation rules

- Use Python 3.10+ and `uv` for dependency management. Keep dependencies in `pyproject.toml`.
- Keep configuration centralized. Read API URLs, credentials, timeouts, data paths, QR public-key settings, and terminal certificate paths from configuration/environment variables; do not scatter constants across modules.
- Separate shared utilities, API resource operations, payment operations, and executable entry points. Avoid duplicating HTTP, cryptographic, or profile-persistence logic.
- Make each resource operation independently reusable. Provide a standalone script for creating one client and a batch initializer that orchestrates clients, additional wallets, merchants, and terminals.
- Use a shared HTTP session for backend requests, apply a timeout, send JSON, check HTTP errors, and validate IDs returned by creation endpoints.
- For each client, generate a unique local directory and its own RSA-2048 key pair. Keep the private key locally; send only the Base64-encoded X.509 SubjectPublicKeyInfo DER public key during signup. Save the backend-generated client UUID and test profile/credentials in that client's `profile.json`.
- Save generated test data under `data/`. Never commit private keys, credentials, generated profiles, QR blobs, or other runtime data.
- Create merchant profiles and additional wallets through their dedicated API operations. The backend creates the primary wallet during client signup.
- Register terminals against merchants. Do not pretend registration provisions certificates: terminal certificate issuance and files are external to this project. Placeholder serial numbers may be used only in test-data initialization.
- Generate payment QR data with `walletId`, `qrTimestamp`, `maxAmount`, and `randToken`. Do not add a client-generated expiry field; the backend determines QR validity from its configured time window.
- Sign the deterministic payload using the client's RSA private key with RSA-PSS/SHA-256. Encrypt the payload and signature using AES-256-GCM, then encrypt the AES key using the backend RSA public key with RSA-OAEP/SHA-256. Include the configured key ID in the envelope.
- Keep QR generation separate from payment submission. The terminal payment request uses its configured client certificate/private key for mTLS, verifies the backend certificate against the configured CA certificate, and maintains a local receipt counter.
- Keep scripts simple: use classes or small objects for reusable operations, provide a `main()` for executable scripts, and avoid unnecessary command-line argument parsing or interactive prompts.
- Keep code free of explanatory comments unless a comment is essential. Prefer clear names and small methods.
- Do not implement backend payment processing, QR decryption/verification, certificate issuance, production key management, or mobile secure-hardware behavior in these test scripts unless explicitly requested.

## Expected entry points

- `create_client.py`: create one client, its key pair, and its local profile.
- `initialize_test_data.py`: create the predefined test dataset by composing the resource operations.
- `payment/generate_payment_qr.py`: generate and save a client's encrypted payment QR.
- `payment/send_pay_request.py`: submit a terminal payment request.

## Change discipline

Preserve the existing API contract and cryptographic formats unless the backend specification changes. When changing a request field, endpoint, key format, or envelope structure, update the implementation and this documentation together. Do not invent backend behavior; identify assumptions explicitly.

# Offline QR Generation

## Important Facts

- **AES-256-GCM** encrypts the complete signed payload efficiently and supports larger payloads.
- **RSA-OAEP-SHA256** encrypts the randomly generated AES key using the backend's public key.
- **RSA-PSS-SHA256** signs the payload using the client's private key, allowing the backend to verify the client's identity and payload integrity.
- A fresh AES key is generated for every QR, avoiding a shared AES secret between client and backend.
- RSA-2048 with OAEP-SHA256 can encrypt at most 190 bytes. Therefore, RSA encrypts only the 32-byte AES key, not the complete payload.

## Protocol

```text
payload = {
    walletId: wallet_id,
    qrTimestamp: current_utc_timestamp(),
    maxAmount: max_amount,
    randToken: generate_random_token()
}

payload_bytes = serialize(payload, sort_fields = true, common_separators)

signature = sign(
    private_key = client_private_key,
    data = payload_bytes,
    algorithm = RSA-PSS,
    hash = SHA256
)

signed_payload = {
    payload: payload,
    signature: Base64(signature)
}

signed_payload_bytes = serialize(signed_payload, sort_fields = true, common_separators)

aes_key = generate_random_key(size = 256 bits)
nonce = generate_random_bytes(size = 12 bytes)

ciphertext = encrypt(
    key = aes_key,
    data = signed_payload_bytes,
    algorithm = AES-256-GCM,
    nonce = nonce
)

encrypted_aes_key = encrypt(
    public_key = backend_public_key,
    data = aes_key,
    algorithm = RSA-OAEP,
    hash = SHA256
)

envelope = {
    kid: backend_key_id,
    alg: "RSA-OAEP-256+A256GCM",
    encryptedKey: Base64(encrypted_key),
    nonce: Base64(nonce),
    ciphertext: Base64(ciphertext)
}

qr_blob = Base64(serialize_json(envelope))
qr_code = generate_qr(qr_blob)
```

1. **Create payload:** Include wallet ID, QR timestamp, maximum payment amount, and a random token.

2. **Serialize payload:** Convert payload to JSON bytes. Ensure serialization is identical on both sides by sorting fields and using common separators.

3. **Sign payload:** Sign the serialized payload using the client's RSA private key with RSA-PSS and SHA-256.

4. **Create signed data:** Combine the original payload and Base64-encoded signature into a JSON object.

5. **Encrypt payload:** Generate a random 256-bit AES key and 12-byte nonce. Encrypt the signed data using AES-256-GCM.

6. **Encrypt AES key:** Encrypt the AES key using the backend's RSA public key with RSA-OAEP-SHA256.

7. **Create envelope:** Combine the key ID (`kid`), algorithm identifier, encrypted AES key, nonce, and ciphertext into the QR envelope.

8. **Generate QR:** Serialize the envelope to JSON, Base64-encode it, and generate the QR code.


## Security Constraints
- Never expose or transmit the client's private key.
- Backend public key can be distributed to clients.
- Use a fresh AES key for every QR and a unique nonce for each encryption.
- Cryptographic verification does not replace business validation or replay prevention.


# Send the Payment Request form POS Device

# Process the Payment in Backend
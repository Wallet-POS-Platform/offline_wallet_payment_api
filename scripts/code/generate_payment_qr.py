import base64
import json
import secrets
from datetime import datetime, timedelta, timezone
from pathlib import Path

import qrcode
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

WALLET_ID = "YOUR_WALLET_UUID"
MAX_AMOUNT = "30.00"
KEY_ID = "qr-2026-01"

STUDENT_PRIVATE_KEY = "keys/student_private.pem"
BACKEND_PUBLIC_KEY = "keys/backend_qr_public.pem"

OUTPUT_BLOB = "qr_blob.txt"
OUTPUT_QR = "student_payment_qr.png"


def b64(value):
    return base64.b64encode(value).decode("ascii")


with open(STUDENT_PRIVATE_KEY, "rb") as file:
    student_private_key = serialization.load_pem_private_key(
        file.read(), password=None
    )

with open(BACKEND_PUBLIC_KEY, "rb") as file:
    backend_public_key = serialization.load_pem_public_key(file.read())

now = datetime.now(timezone.utc)

payload = {
    "walletId": WALLET_ID,
    "qrTimestamp": now.isoformat(),
    "maxAmount": MAX_AMOUNT,
    "randToken": secrets.token_urlsafe(32)
}

payload_bytes = json.dumps(
    payload, sort_keys=True, separators=(",", ":")
).encode()

signature = student_private_key.sign(payload_bytes)

plaintext = json.dumps(
    {"payload": payload, "signature": b64(signature)},
    sort_keys=True,
    separators=(",", ":")
).encode()

aes_key = AESGCM.generate_key(bit_length=256)
nonce = secrets.token_bytes(12)
ciphertext = AESGCM(aes_key).encrypt(nonce, plaintext, None)

encrypted_key = backend_public_key.encrypt(
    aes_key,
    padding.OAEP(
        mgf=padding.MGF1(algorithm=hashes.SHA256()),
        algorithm=hashes.SHA256(),
        label=None
    )
)

envelope = {
    "kid": KEY_ID,
    "alg": "RSA-OAEP-256+A256GCM",
    "encryptedKey": b64(encrypted_key),
    "nonce": b64(nonce),
    "ciphertext": b64(ciphertext)
}

qr_blob = b64(json.dumps(
    envelope, sort_keys=True, separators=(",", ":")
).encode())

Path(OUTPUT_BLOB).write_text(qr_blob, encoding="utf-8")
qrcode.make(qr_blob).save(OUTPUT_QR)

print(f"QR generated: {OUTPUT_QR}")

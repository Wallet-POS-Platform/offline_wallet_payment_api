import base64
import json
import secrets
from datetime import datetime, timezone
from pathlib import Path

import qrcode
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


class PaymentQrGenerator:
    def __init__(self, client_directory: Path, backend_public_key: Path, key_id: str):
        self.client_directory = client_directory
        self.backend_public_key_path = backend_public_key
        self.key_id = key_id

    @staticmethod
    def b64(value: bytes) -> str:
        return base64.b64encode(value).decode("ascii")

    def generate(self, wallet_id: str, max_amount: str) -> str:
        private_path = self.client_directory / "private.pem"
        student_private_key = serialization.load_pem_private_key(
            private_path.read_bytes(), password=None
        )
        backend_public_key = serialization.load_pem_public_key(
            self.backend_public_key_path.read_bytes()
        )

        payload = {
            "walletId": wallet_id,
            "qrTimestamp": datetime.now(timezone.utc).isoformat(),
            "maxAmount": max_amount,
            "randToken": secrets.token_urlsafe(32),
        }
        payload_bytes = json.dumps(
            payload, sort_keys=True, separators=(",", ":")
        ).encode()
        signature = student_private_key.sign(
            payload_bytes,
            padding.PSS(
                mgf=padding.MGF1(hashes.SHA256()),
                salt_length=padding.PSS.MAX_LENGTH,
            ),
            hashes.SHA256(),
        )

        plaintext = json.dumps(
            {"payload": payload, "signature": self.b64(signature)},
            sort_keys=True,
            separators=(",", ":"),
        ).encode()

        aes_key = AESGCM.generate_key(bit_length=256)

        nonce = secrets.token_bytes(12)
        ciphertext = AESGCM(aes_key).encrypt(nonce, plaintext, None)

        encrypted_key = backend_public_key.encrypt(
            aes_key,
            padding.OAEP(
                mgf=padding.MGF1(algorithm=hashes.SHA256()),
                algorithm=hashes.SHA256(),
                label=None,
            ),
        )

        print(aes_key)
        print(self.b64(aes_key))
        print(self.b64(encrypted_key))

        envelope = {
            "kid": self.key_id,
            "alg": "RSA-OAEP-256+A256GCM",
            "encryptedKey": self.b64(encrypted_key),
            "nonce": self.b64(nonce),
            "ciphertext": self.b64(ciphertext),
        }

        blob = self.b64(json.dumps(
            envelope, sort_keys=True, separators=(",", ":")
        ).encode())

        (self.client_directory / "qr_blob.txt").write_text(blob, encoding="utf-8")
        qrcode.make(blob).save(self.client_directory / "payment_qr.png")
        return blob

import secrets
import string
import uuid
from pathlib import Path
from typing import Any

from common.api import WalletApi
from common.crypto import ClientKeyStore
from common.profile import ProfileStore
from config import DATA_DIR


class ClientCreator:
    def __init__(self, api: WalletApi | None = None):
        self.api = api or WalletApi()
        self.keys = ClientKeyStore()
        self.profiles = ProfileStore()

    @staticmethod
    def password() -> str:
        alphabet = string.ascii_letters + string.digits + "!@#$%^&*"
        required = [
            secrets.choice(string.ascii_lowercase),
            secrets.choice(string.ascii_uppercase),
            secrets.choice(string.digits),
            secrets.choice("!@#$%^&*"),
        ]
        required.extend(secrets.choice(alphabet) for _ in range(12))
        secrets.SystemRandom().shuffle(required)
        return "".join(required)

    @staticmethod
    def username(prefix: str) -> str:
        prefix = "".join(c.lower() for c in prefix if c.isalnum() or c in "._-")
        return f"{prefix[:13]}_{uuid.uuid4().hex[:6]}"[:20]

    def create(self, profile: dict[str, Any]) -> dict[str, Any]:
        username = self.username(profile["usernamePrefix"])
        directory = DATA_DIR / "clients" / username
        public_key = self.keys.create(directory)

        request = {
            "username": username,
            "password": self.password(),
            "firstName": profile["firstName"],
            "lastName": profile["lastName"],
            "address": profile.get("address"),
            "phoneNumber": profile.get("phoneNumber"),
            "countryCode": profile["countryCode"],
            "publicKey": public_key,
            "currency": profile.get("currency", "EUR"),
        }

        response = self.api.post("/api/v1/clients", request)
        client_id = self.api.require_id(response, "Client")

        saved_profile = {
            "id": client_id,
            "username": username,
            "password": request["password"],
            "firstName": profile["firstName"],
            "lastName": profile["lastName"],
            "address": profile.get("address"),
            "phoneNumber": profile.get("phoneNumber"),
            "countryCode": profile["countryCode"],
            "currency": profile.get("currency", "EUR"),
            "apiResponse": response,
        }
        self.profiles.save(directory, saved_profile)
        return saved_profile

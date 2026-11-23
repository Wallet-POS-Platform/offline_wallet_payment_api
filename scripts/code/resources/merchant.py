import secrets
import string
import uuid
from pathlib import Path
from typing import Any

from common.api import WalletApi
from common.profile import ProfileStore
from config import DATA_DIR


class MerchantCreator:
    def __init__(self, api: WalletApi | None = None):
        self.api = api or WalletApi()
        self.profiles = ProfileStore()

    @staticmethod
    def username(prefix: str) -> str:
        prefix = "".join(c.lower() for c in prefix if c.isalnum() or c in "._-")
        return f"{prefix[:13]}_{uuid.uuid4().hex[:6]}"[:20]

    @staticmethod
    def password() -> str:
        alphabet = string.ascii_letters + string.digits + "!@#$%^&*"
        return "".join(secrets.choice(alphabet) for _ in range(16))

    def create(self, profile: dict[str, Any]) -> dict[str, Any]:
        username = self.username(profile["usernamePrefix"])
        request = {
            "username": username,
            "password": self.password(),
            "businessName": profile["businessName"],
            "category": profile.get("category"),
            "address": profile.get("address"),
            "countryCode": profile["countryCode"],
            "payoutIBAN": profile["payoutIBAN"],
            "settleType": profile["settleType"],
            "currency": profile.get("currency", "EUR"),
        }
        response = self.api.post("/api/v1/merchants", request)
        merchant_id = self.api.require_id(response, "Merchant")
        saved = {
            "id": merchant_id,
            "username": username,
            "password": request["password"],
            **profile,
            "apiResponse": response,
        }
        directory = DATA_DIR / "merchants" / username
        self.profiles.save(directory, saved)
        return saved

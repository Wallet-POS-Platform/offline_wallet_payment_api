from typing import Any

from common.api import WalletApi


class WalletCreator:
    def __init__(self, api: WalletApi | None = None):
        self.api = api or WalletApi()

    def create_sub_wallet(self, client_id: str, name: str, currency: str = "EUR") -> dict[str, Any]:
        return self.api.post(
            f"/api/v1/clients/{client_id}/wallet",
            {"name": name, "currency": currency},
        )

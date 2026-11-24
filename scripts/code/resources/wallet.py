from typing import Any
from common.api import WalletApi


class WalletCreator:
    def __init__(self, api: WalletApi):
        self.api = api

    def create_sub_wallet(
        self,
        client_id: str,
        client_username: str,
        client_password: str,
        name: str,
        currency: str = "EUR",
    ) -> dict[str, Any]:

        return self.api.post(
            f"/api/v1/clients/{client_id}/wallet",
            {
                "name": name,
                "currency": currency,
            },
            credentials=(client_username, client_password),
        )

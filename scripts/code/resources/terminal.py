from typing import Any

from common.api import WalletApi


class TerminalCreator:
    def __init__(self, api: WalletApi | None = None):
        self.api = api or WalletApi()

    def create(self, merchant_id: str, name: str, certificate_serial_number: str) -> dict[str, Any]:
        return self.api.post(
            f"/api/v1/merchants/{merchant_id}/terminals",
            {
                "name": name,
                "certificateSerialNumber": certificate_serial_number,
            },
        )

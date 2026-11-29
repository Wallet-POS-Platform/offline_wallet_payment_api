from datetime import datetime, timezone
from pathlib import Path
from typing import Any

import requests

class PaymentRequestSender:
    def __init__(
        self,
        base_url: str,
        terminal_id: str,
        terminal_directory: Path,
        merchant_username: str,
        merchant_password: str,
    ):
        self.base_url = base_url.rstrip("/")
        self.terminal_id = terminal_id
        self.terminal_directory = terminal_directory
        self.merchant_username = merchant_username
        self.merchant_password = merchant_password

        self.terminal_directory.mkdir(parents=True, exist_ok=True)

    def next_receipt_number(self) -> str:
        counter_file = self.terminal_directory / "receipt_counter.txt"

        counter = (
            int(counter_file.read_text(encoding="utf-8"))
            if counter_file.exists()
            else 0
        )

        counter += 1

        counter_file.write_text(str(counter), encoding="utf-8")

        return f"R-{counter:08d}"

    def send(
        self,
        qr_blob: str,
        order_amount: str,
        vat_rate: str,
    ) -> dict[str, Any]:

        payload = {
            "receiptNumber": self.next_receipt_number(),
            "terminalTimestamp": datetime.now(timezone.utc).isoformat(),
            "orderAmount": order_amount,
            "vatRate": vat_rate,
            "qrBlob": qr_blob,
        }

        response = requests.post(
            f"{self.base_url}/api/v1/terminals/{self.terminal_id}/pay",
            json=payload,
            auth=(
                self.merchant_username,
                self.merchant_password,
            ),
            timeout=60,
        )

        if not response.ok:
            print(f"HTTP Status: {response.status_code}")
            print("Response body:")
            print(response.text)

        response.raise_for_status()

        return response.json()

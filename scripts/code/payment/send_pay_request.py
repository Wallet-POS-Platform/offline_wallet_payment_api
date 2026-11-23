import json
from datetime import datetime, timezone
from pathlib import Path

import requests


class PaymentRequestSender:
    def __init__(
        self,
        base_url: str,
        terminal_id: str,
        terminal_cert: Path,
        terminal_key: Path,
        server_ca: Path,
        terminal_directory: Path,
    ):
        self.base_url = base_url.rstrip("/")
        self.terminal_id = terminal_id
        self.terminal_cert = terminal_cert
        self.terminal_key = terminal_key
        self.server_ca = server_ca
        self.terminal_directory = terminal_directory

    def next_receipt_number(self) -> str:
        counter_file = self.terminal_directory / "receipt_counter.txt"
        counter = int(counter_file.read_text()) if counter_file.exists() else 0
        counter += 1
        counter_file.write_text(str(counter), encoding="utf-8")
        return f"R-{counter:08d}"

    def send(self, qr_blob: str, order_amount: str, vat_rate: str) -> dict:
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
            cert=(str(self.terminal_cert), str(self.terminal_key)),
            verify=str(self.server_ca),
            timeout=20,
        )
        response.raise_for_status()
        return response.json()


def main():
    from config import SERVER_CA_CERT, TERMINAL_BASE_URL, TERMINAL_CERT_DIR

    terminal_id = "YOUR_TERMINAL_UUID"
    terminal_directory = TERMINAL_CERT_DIR / terminal_id
    qr_blob = Path("data/clients/CLIENT_USERNAME/qr_blob.txt").read_text().strip()
    sender = PaymentRequestSender(
        TERMINAL_BASE_URL,
        terminal_id,
        terminal_directory / "terminal.crt",
        terminal_directory / "terminal.key",
        SERVER_CA_CERT,
        terminal_directory,
    )
    result = sender.send(qr_blob, "12.50", "19.00")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()

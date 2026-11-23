import json
from datetime import datetime, timezone
from pathlib import Path

import requests

BASE_URL = "https://localhost:8443"
TERMINAL_ID = "YOUR_TERMINAL_UUID"
ORDER_AMOUNT = "12.50"
VAT_RATE = "19.00"

QR_BLOB_FILE = "qr_blob.txt"
COUNTER_FILE = "receipt_counter.txt"

TERMINAL_CERT = "certs/terminal.crt"
TERMINAL_KEY = "certs/terminal.key"
SERVER_CA = "certs/root_ca.crt"


def next_receipt_number():
    counter_path = Path(COUNTER_FILE)
    counter = int(counter_path.read_text()) if counter_path.exists() else 0
    counter += 1
    counter_path.write_text(str(counter))
    return f"R-{counter:08d}"


qr_blob = Path(QR_BLOB_FILE).read_text(encoding="utf-8").strip()
receipt_number = next_receipt_number()

request_body = {
    "receiptNumber": receipt_number,
    "terminalTimestamp": datetime.now(timezone.utc).isoformat(),
    "orderAmount": ORDER_AMOUNT,
    "vatRate": VAT_RATE,
    "qrBlob": qr_blob
}

response = requests.post(
    f"{BASE_URL}/api/v1/terminals/{TERMINAL_ID}/pay",
    json=request_body,
    cert=(TERMINAL_CERT, TERMINAL_KEY),
    verify=SERVER_CA,
    timeout=20
)

response.raise_for_status()
print(json.dumps(response.json(), indent=2))

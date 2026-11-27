import json

from config import (
    BACKEND_QR_KEY_ID,
    BACKEND_QR_PUBLIC_KEY,
    DATA_DIR,
    TERMINAL_BASE_URL,
)

from payment.generate_payment_qr import PaymentQrGenerator
from payment.send_pay_request import PaymentRequestSender

def main():
    client_username = "amelia_fd5d32"
    wallet_id = "27a5e467-b1a2-4bda-8fa9-4c321d303741"

    merchant_username = "kandy_market_bcc16a"
    merchant_password = "E@1!SYbiP#gAwggf"
    terminal_id = "3d4ceb2f-5c45-4560-8731-7269fe7ae175"

    max_amount = "20.00"
    order_amount = "12.50"
    vat_rate = "19.00"

    # 1. Load client profile
    client_directory = DATA_DIR / "clients" / client_username

    # 2. Generate encrypted and signed QR
    qr_generator = PaymentQrGenerator(
        client_directory=client_directory,
        backend_public_key=BACKEND_QR_PUBLIC_KEY,
        key_id=BACKEND_QR_KEY_ID,
    )

    qr_blob = qr_generator.generate(
        wallet_id=wallet_id,
        max_amount=max_amount,
    )

    print("Payment QR generated successfully.")
    print(f"QR image: {client_directory / 'payment_qr.png'}")

    # 3. Load merchant profile
    merchant_directory = DATA_DIR / "merchants" / merchant_username

    # 4. Initialize terminal payment sender
    terminal_directory = DATA_DIR / "terminals" / terminal_id

    sender = PaymentRequestSender(
        base_url=TERMINAL_BASE_URL,
        terminal_id=terminal_id,
        terminal_directory=terminal_directory,
        merchant_username=merchant_username,
        merchant_password=merchant_password,
    )

    # 5. Submit payment request with generated QR blob
    result = sender.send(
        qr_blob=qr_blob,
        order_amount=order_amount,
        vat_rate=vat_rate,
    )

    print("\nPayment response:")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()

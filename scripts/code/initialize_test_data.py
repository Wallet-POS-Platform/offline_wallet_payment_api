import random
from common.api import WalletApi

from resources.client import ClientCreator
from resources.wallet import WalletCreator
from resources.merchant import MerchantCreator
from resources.terminal import TerminalCreator


CLIENT_PROFILES = [
    # ("amelia", "Amelia", "Schneider", "Leopoldstraße 58, 80802 München", "+4915112345601"),
    # ("leon", "Leon", "Fischer", "Fraunhoferstraße 17, 80469 München", "+4915112345602"),
    # ("sophia", "Sophia", "Weber", "Türkenstraße 12, 80799 München", "+4915112345603"),
    # ("noah", "Noah", "Müller", "Haidhausen, München", "+4915112345604"),
    # ("emma", "Emma", "Wagner", "Schwabing, München", "+4915112345605"),
]

MERCHANT_PROFILES = [
    ("kandy_market", "Kandy Corner Market GmbH", "Retail", "Sendlinger Straße 24, 80331 München", "DE89370400440532013000"),
    ("campus_cafe", "Campus Café GmbH", "Food & Beverage", "Geschwister-Scholl-Platz 1, München", "DE89370400440532013000"),
    ("city_books", "City Books GmbH", "Books", "Sonnenstraße 15, München", "DE89370400440532013000"),
]


def main():
    api = WalletApi()

    client_creator = ClientCreator(api)
    wallet_creator = WalletCreator(api)
    merchant_creator = MerchantCreator(api)
    terminal_creator = TerminalCreator(api)

    clients = []
    merchants = []

    for prefix, first, last, address, phone in CLIENT_PROFILES:
        client = client_creator.create({
            "usernamePrefix": prefix,
            "firstName": first,
            "lastName": last,
            "address": address,
            "phoneNumber": phone,
            "countryCode": "DE",
            "currency": "EUR",
        })
        clients.append(client)
        for index in range(random.randint(0, 5)):
            wallet_creator.create_sub_wallet(
                client["id"],
                client_username=client["username"],
                client_password=client["password"],
                name=random.choice(["Travel", "Savings", "Grocery", "Medicine", "Canteen", "Sports"]),
                currency=client["currency"]
            )
        print(f"Created client: {client['id']}")

    for prefix, name, category, address, iban in MERCHANT_PROFILES:
        merchant = merchant_creator.create({
            "usernamePrefix": prefix,
            "businessName": name,
            "category": category,
            "address": address,
            "countryCode": "DE",
            "payoutIBAN": iban,
            "settleType": "MONTHLY",
            "currency": "EUR",
        })
        merchants.append(merchant)
        for index in range(random.randint(1, 3)):
            terminal = terminal_creator.create(
                merchant["id"],
                merchant_username=merchant["username"],
                merchant_password=merchant["password"],
                name=f"POS Terminal {index + 1}",
                certificate_serial_number=f"{prefix.upper()}-POS-{index + 1:04d}",
            )
            print(f"Created terminal: {terminal.get('id')}")

        print(f"Created merchant: {merchant['id']}")

    print(f"Completed: {len(clients)} clients, {len(merchants)} merchants")


if __name__ == "__main__":
    main()

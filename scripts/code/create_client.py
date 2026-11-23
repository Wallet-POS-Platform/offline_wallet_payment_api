from resources.client import ClientCreator


def main():
    profile = {
        "usernamePrefix": "amelia",
        "firstName": "Amelia",
        "lastName": "Schneider",
        "address": "Leopoldstraße 58, 80802 München",
        "phoneNumber": "+4915112345601",
        "countryCode": "DE",
        "currency": "EUR",
    }
    client = ClientCreator().create(profile)
    print(f"Created client {client['id']}")
    print(f"Profile: data/clients/{client['username']}/profile.json")


if __name__ == "__main__":
    main()

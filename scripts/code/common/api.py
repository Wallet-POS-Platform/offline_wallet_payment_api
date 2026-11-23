from typing import Any

import requests
from requests.auth import HTTPBasicAuth

from config import API_BASE_URL, API_PASSWORD, API_TIMEOUT, API_USERNAME


class WalletApi:
    def __init__(self):
        self.session = requests.Session()
        self.session.auth = HTTPBasicAuth(API_USERNAME, API_PASSWORD)
        self.session.headers.update({"Accept": "application/json"})

    def post(self, path: str, payload: dict[str, Any]) -> dict[str, Any]:
        response = self.session.post(
            f"{API_BASE_URL}{path}",
            json=payload,
            timeout=API_TIMEOUT,
        )
        response.raise_for_status()
        if not response.content:
            return {}
        result = response.json()
        if not isinstance(result, dict):
            raise RuntimeError(f"Unexpected API response: {result!r}")
        return result

    @staticmethod
    def require_id(response: dict[str, Any], resource: str) -> str:
        value = response.get("id")
        if not value:
            raise RuntimeError(f"{resource} response does not contain id: {response}")
        return str(value)

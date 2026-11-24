from typing import Any

import requests
from requests.auth import HTTPBasicAuth

from config import API_BASE_URL, API_TIMEOUT


class WalletApi:
    def __init__(self):
        self.session = requests.Session()
        self.session.headers.update({"Accept": "application/json"})

    def post(self,path: str,payload: dict[str, Any], credentials: tuple[str, str] | None = None) -> dict[str, Any]:

        auth = (
            HTTPBasicAuth(*credentials)
            if credentials is not None
            else None
        )

        response = self.session.post(
            f"{API_BASE_URL}{path}",
            json=payload,
            auth=auth,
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

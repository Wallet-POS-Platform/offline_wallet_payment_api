import os
from pathlib import Path

API_BASE_URL = os.getenv("API_BASE_URL", "http://localhost:8080").rstrip("/")
API_USERNAME = os.getenv("API_USERNAME", "user")
API_PASSWORD = os.getenv("API_PASSWORD", "apple")
API_TIMEOUT = 20
DATA_DIR = Path(os.getenv("DATA_DIR", "data"))
TERMINAL_BASE_URL = os.getenv("TERMINAL_BASE_URL", "https://localhost:8080")
TERMINAL_CERT_DIR = Path(os.getenv("TERMINAL_CERT_DIR", "certs/terminals"))
SERVER_CA_CERT = Path(os.getenv("SERVER_CA_CERT", "certs/root_ca.crt"))
BACKEND_QR_PUBLIC_KEY = Path(os.getenv("BACKEND_QR_PUBLIC_KEY", "keys/backend_qr_public.pem"))
BACKEND_QR_KEY_ID = os.getenv("BACKEND_QR_KEY_ID", "qr-2026-01")

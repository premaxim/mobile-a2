"""Einstellungen aus Umgebungsvariablen bzw. der nicht eingecheckten .env im Projektordner."""
import os
from pathlib import Path

from dotenv import load_dotenv

load_dotenv(Path(__file__).resolve().parents[2] / ".env")

KI_BASE_URL = os.getenv("KI_BASE_URL", "http://127.0.0.1:11434/v1/")
KI_MODELL = os.getenv("KI_MODELL", "qwen2.5:7b")
KI_API_KEY = os.getenv("KI_API_KEY", "ollama")  # Ollama braucht keinen Schlüssel
KI_TIMEOUT_S = float(os.getenv("KI_TIMEOUT_S", "20"))
KI_MAX_TOKENS = int(os.getenv("KI_MAX_TOKENS", "120"))

FIREBASE_DIENSTKONTO = os.getenv("FIREBASE_DIENSTKONTO", "")

MAX_BESCHREIBUNG = int(os.getenv("MAX_BESCHREIBUNG", "1000"))
LIMIT_PRO_MINUTE = int(os.getenv("LIMIT_PRO_MINUTE", "5"))
LIMIT_PRO_TAG = int(os.getenv("LIMIT_PRO_TAG", "50"))

API_DOKU = os.getenv("API_DOKU", "0") == "1"
